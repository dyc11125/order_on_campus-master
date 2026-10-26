package com.dyc.ooc.task;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dyc.ooc.domain.pojo.TOrder;
import com.dyc.ooc.domain.pojo.TSeckillActivity;
import com.dyc.ooc.mapper.TOrderMapper;
import com.dyc.ooc.mapper.TSeckillActivityMapper;
import com.dyc.ooc.service.TSeckillActivityService;
import com.dyc.ooc.service.impl.TSeckillActivityServiceImpl;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * 秒杀链路一致性巡检（只读，只告警不修复）
 * <p>
 * <b>这条是干什么的</b>：秒杀是「Redis 先占名额 → 发 MQ → 消费者后落库」两步走。后一步失败时
 * 代码会<b>回补</b>（名额退回 Redis + 删掉占位）；但<b>如果回补自己失败了</b>（Redis 那一刻不可用），
 * {@link TSeckillActivityServiceImpl#compensate} 只打一行 log.error 就结束了——没有重试、没有补救、
 * 没有任何人会知道。本类就是给这条链路加一双盯着它的眼睛：每分钟核对几个本该相等的数字，不等就喊。
 * <p>
 * <b>为什么只告警不修复</b>：Redis 里存的是「预扣名额」，比 DB <b>多知道「在途」这件事</b>——
 * 抢购瞬间 Redis 就扣了，而订单要等 MQ 消费者落库。所以活动进行中
 * {@code Redis库存 != 库存-已售} 是<b>正常的</b>（差值 = 在途消息数）。
 * 想"以 DB 为准"直接覆盖 Redis，就会把在途名额再发一遍，那几条消息随后落库 ⇒ 制造出
 * 一批「抢到没订单」的用户——<b>对账任务本该防的问题，按字面实现反而会造出来</b>。
 * 而"在途消息数"这个量在<b>共用队列</b>架构下拿不到（{@code seckill.order.queue} 是所有活动
 * 共用的一条队列，RabbitMQ 的队列深度是队列级的，没法归到单个活动头上）。所以自动修复无解，
 * 定稿为「只读 + 告警 + 人工介入」。
 * <p>
 * <b>三条判据的分工</b>（每条抓不同的东西，缺一条就有一类故障是瞎的）：
 * <ul>
 *   <li><b>A</b> {@code R + P == S}：Redis 内部名额守恒。抓「库存 key 与占位被单边改动」</li>
 *   <li><b>B</b> {@code P - O > 0} 持续超阈值：抓<b>回补丢失 / 占位未释放 / MQ 积压 / 消费者宕机</b>
 *       ——这条才是抓「回补失败」的主力，A 抓不到它（见 {@link #judgeA} 注释）</li>
 *   <li><b>C</b> {@code sold == O}：DB 内部自洽。抓「已售计数漏执行或重复执行」，
 *       是唯一能抓「双重取消」（超时消费者与手动取消竞争）的一条</li>
 * </ul>
 * <p>
 * ⚠️ <b>本类不对 Redis 或 DB 做任何写操作</b>，唯一的"写"是内存里的跨轮次快照。
 */
@Slf4j
@Component
public class SeckillReconcileTask {

    /** 库存 key 前缀：直接复用秒杀服务里的常量，避免 key 格式出现第二处定义 */
    private static final String STOCK_KEY_PREFIX = TSeckillActivityServiceImpl.STOCK_KEY_PREFIX;

    /**
     * 巡检周期。用 fixedDelay 而非 fixedRate：fixedRate 是「固定速率」，
     * 上一轮还没跑完下一轮就开跑（巡检自己叠自己）；fixedDelay 是「上一轮跑完再等这么久」。
     */
    private static final long RECONCILE_INTERVAL_MS = 60_000;

    /**
     * 判据 B 的持续窗口：占位比订单多、且<b>持续</b>超过这么久才告警。
     * <p>
     * 这个窗口是必需的、不是保险：正常抢购的在途消息只存活毫秒到秒级，不设窗口就会在
     * 每次有人抢购时误报。<b>120s 是经验值</b>——取「远大于正常落库耗时」的量级
     * （本项目正常落库百毫秒级）。严谨做法是拿消费者耗时的 P99 的 3~5 倍来定，本项目没这个数据。
     */
    private static final long IN_FLIGHT_GRACE_MS = 120_000;

    /**
     * 库存 key 在活动结束后仍保留的时长，与 {@code TSeckillActivityServiceImpl.KEY_TTL_BUFFER_SECONDS} 对齐。
     * 用来划巡检范围：活动结束后超过这个时长，key 必然已过期，没什么可对的了。
     */
    private static final long KEY_TTL_BUFFER_SECONDS = 3600;

    @Autowired
    private TSeckillActivityService tSeckillActivityService;

    @Autowired
    private TSeckillActivityMapper tSeckillActivityMapper;

    @Autowired
    private TOrderMapper tOrderMapper;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Autowired
    private PlatformTransactionManager transactionManager;

    /**
     * 只读事务模板。为什么不直接在方法上打 {@code @Transactional(readOnly = true)}：
     * <b>同类内部调用不走 Spring 代理</b>，注解会静默失效、事务根本不开（本类的方法都是自己调的）。
     * 用 TransactionTemplate 显式开事务，绕开这个静默陷阱。
     */
    private TransactionTemplate readOnlyTx;

    /**
     * 跨轮次快照：activityId → 首次发现「占位比订单多」的时刻。
     * 判据 B 的「持续」靠它；恢复（差值归零）时清掉，下次重新计时。
     * 单实例内存即可——重启丢历史只意味着重新计一次 120s，不影响正确性。
     */
    private final Map<Long, Long> abnormalSince = new ConcurrentHashMap<>();

    @PostConstruct
    void initReadOnlyTx() {
        this.readOnlyTx = new TransactionTemplate(transactionManager);
        this.readOnlyTx.setReadOnly(true);
    }

    /**
     * 巡检入口：每分钟一轮，逐活动跑三条判据。
     * 单个活动异常不影响本轮其它活动（逐条 try-catch），整轮异常也不影响下一轮（fixedDelay）。
     */
    @Scheduled(fixedDelay = RECONCILE_INTERVAL_MS, initialDelay = 20_000)
    public void reconcile() {
        List<TSeckillActivity> activities;
        try {
            // 巡检范围：启用中，且「刚结束不到 1 小时」也可能还有 key 没过期
            activities = tSeckillActivityMapper.selectList(new LambdaQueryWrapper<TSeckillActivity>()
                    .eq(TSeckillActivity::getStatus, 1)
                    .gt(TSeckillActivity::getEndTime, LocalDateTime.now().minusSeconds(KEY_TTL_BUFFER_SECONDS)));
        } catch (Exception e) {
            log.error("[秒杀巡检] 巡检范围查询失败，本轮跳过", e);
            return;
        }
        if (activities.isEmpty()) {
            return;
        }

        // 快照只保留仍在巡检范围内的活动，避免集合无限增长
        abnormalSince.keySet().retainAll(activities.stream().map(TSeckillActivity::getId).collect(Collectors.toSet()));

        int checked = 0;
        int abnormal = 0;
        for (TSeckillActivity activity : activities) {
            try {
                RoundResult result = inspect(activity.getId());
                if (result != RoundResult.SKIPPED) {
                    checked++;
                }
                if (result == RoundResult.ABNORMAL) {
                    abnormal++;
                }
            } catch (Exception e) {
                // 巡检本身出错也算「本轮没查干净」，不能让心跳行说成"账目正常"
                log.error("[秒杀巡检] 活动 {} 本轮巡检异常", activity.getId(), e);
                abnormal++;
            }
        }
        // 绿色心跳：账平的时候也要有一行，否则「巡检在跑吗」只能靠猜。没有活动的轮次完全静默。
        // ⚠️ 这一行必须排除异常轮次：否则同一轮里「judge=A level=HIGH」和「账目正常」会挨着打出来，
        // 自相矛盾——扫日志的人反而会以为那条 ERROR 是噪音（这个 bug 是 2026-07-30 实测巡检时自己抓到的）
        if (checked > 0) {
            if (abnormal == 0) {
                log.info("[秒杀巡检] 本轮巡检 {} 个已预热活动，账目正常", checked);
            } else {
                log.warn("[秒杀巡检] 本轮巡检 {} 个已预热活动，其中 {} 个异常（详见本轮 [秒杀巡检][异常] 行）",
                        checked, abnormal);
            }
        }
    }

    /** 单个活动本轮巡检的结论 */
    private enum RoundResult {
        /** 没得对：库存 key 不存在（未预热 / 已下架 / 已删除）或巡检期间活动被删 —— 不是「不一致」 */
        SKIPPED,
        /** 查了，三条判据都没报 */
        CLEAN,
        /** 查了，有判据报异常 */
        ABNORMAL
    }

    /**
     * 巡检单个活动
     *
     * @return {@link RoundResult#SKIPPED} 表示没得对（库存 key 不存在 = 未预热 / 已下架 / 已删除，
     *         这属于「没得对」而不是「不一致」）
     */
    private RoundResult inspect(Long activityId) {
        String stockKey = STOCK_KEY_PREFIX + activityId;

        // 第一次读库存：作为判据 A 比较的基准值
        String r1 = stringRedisTemplate.opsForValue().get(stockKey);
        if (r1 == null) {
            abnormalSince.remove(activityId);
            return RoundResult.SKIPPED;
        }

        // 数占位 key（SCAN 遍历，非快照读）
        long p = tSeckillActivityService.countPlaceholderKeys(activityId);

        // 第二次读库存：与第一次相同 ⇒ 数 P 的过程中没有抢购/回补落在窗口内 ⇒ R 与 P 同源
        String r2 = stringRedisTemplate.opsForValue().get(stockKey);

        // DB 侧两个数必须在同一个只读事务里读，见 loadDbState 的说明
        DbState db = readOnlyTx.execute(status -> loadDbState(activityId));
        if (db == null) {
            // 巡检期间活动被删了
            abnormalSince.remove(activityId);
            return RoundResult.SKIPPED;
        }

        boolean abnormal = judgeC(activityId, db);
        abnormal |= judgeA(activityId, r1, r2, p, db);
        abnormal |= judgeB(activityId, r1, p, db);
        return abnormal ? RoundResult.ABNORMAL : RoundResult.CLEAN;
    }

    /**
     * 读 DB 侧状态。<b>必须在同一个事务里读这两样</b>：
     * 一次订单取消会把「sold-1」和「订单 status 变 4」放在同一个事务里提交，
     * 但如果巡检用两次独立查询去读，那次提交完全可能恰好落在两次查询之间——
     * 读到旧的 sold 配上新的订单数 ⇒ 造出一个根本不存在的差异。
     * 放进同一个只读事务后，MySQL RR 隔离级别下两次快照读共用一份 ReadView，
     * 拿到的是同一时刻的一致视图，这个窗口就从「概率很小」变成「不可能」。
     */
    private DbState loadDbState(Long activityId) {
        TSeckillActivity activity = tSeckillActivityMapper.selectById(activityId);
        if (activity == null || activity.getSeckillStock() == null) {
            return null;
        }
        // 未取消的秒杀订单数。等价于生成列 seckill_active = 1
        // （seckill_active = IF(seckill_activity_id IS NOT NULL AND status <> 4, 1, NULL)，
        //   这里 seckill_activity_id = ? 已经不是 NULL，所以 status <> 4 就是它的充要条件）
        Long orderCount = tOrderMapper.selectCount(new LambdaQueryWrapper<TOrder>()
                .eq(TOrder::getSeckillActivityId, activityId)
                .ne(TOrder::getStatus, 4));
        return new DbState(activity.getSeckillStock(),
                activity.getSold() == null ? 0 : activity.getSold(),
                orderCount == null ? 0 : orderCount);
    }

    /**
     * 判据 C：DB 自洽 —— 已售数 == 未取消的秒杀订单数。
     * <p>
     * 抓的是 {@code incrSold} / {@code decrSold} 漏执行或<b>重复执行</b>。重复执行的真实场景是
     * 「双重取消」：超时消费者读到 status==0 之后要先去调 {@code alipay.trade.close}（一次 HTTP），
     * 再回来删单；这段时间里用户完全可能自己点了取消，于是两条路都调了
     * {@code compensateOnCancel} ⇒ sold 被减两次而订单只取消一次。
     * <p>
     * 这个场景<b>判据 A 和 B 都抓不到</b>：{@code compensate.lua} 的占位判据让第二次 INCR 被跳过
     * （占位已被第一次 DEL），R 只 +1、P 只 -1 ⇒ R+P 不变；占位与订单同步减少 ⇒ F 也不变。
     * 只有这条会报。这也是它尽管只有一行 SQL、也必须留着的原因。
     */
    private boolean judgeC(Long activityId, DbState db) {
        long diff = db.sold - db.orderCount;
        if (diff == 0) {
            return false;
        }
        log.error("[秒杀巡检][异常] activityId={} judge=C level=HIGH R=- P=- S={} sold={} O={} diff={} "
                        + "说明=DB 自洽性破坏（已售数与未取消订单数不符），疑 incrSold/decrSold 漏执行或重复执行"
                        + "（典型如超时消费者与手动取消竞争导致双重回补）",
                activityId, db.stock, db.sold, db.orderCount, diff);
        return true;
    }

    /**
     * 判据 A：Redis 名额守恒 —— {@code R + P == S}。
     * <p>
     * 为什么恒成立：{@code seckill.lua} 里「SET 占位 + DECR 库存」是同脚本原子执行，
     * {@code compensate.lua} 里「INCR 库存 + DEL 占位」也是。每个名额永远处在
     * 「在库存里」或「被人占着」两种状态之一 ⇒ 每次抢购 R-1 P+1、每次回补 R+1 P-1，
     * 和恒为 S（取消走的是同一条回补路径，不破坏它）。
     * <p>
     * ⚠️ <b>它抓不到「回补整体失败」</b>：回补的 INCR 和 DEL 在同一个脚本里，Redis 不可用时
     * <b>两个一起没执行</b>，R 少 1、P 多 1，等式照样成立。那个场景归判据 B 管。
     * 本条真正抓的是<b>单边改动</b>——比如「改了活动配额但没重新预热」（{@code preheat} 用
     * setIfAbsent，key 已在就跳过，旧值会一直留着）。
     * <p>
     * ⚠️ <b>SCAN 没有快照语义</b>（遍历期间新增/删除的 key 返回与否不确定），所以数 P 的窗口里
     * 若发生过写，R 与 P 就不同源了，会出现 ±1 的假差异——而 D&lt;0 那一侧是要直接报 ERROR 的，
     * 等于在抢购最激烈的时候满屏红字。解法不是"并发小所以忽略"，而是用前后两次读 R 判断本轮
     * 数字是否取自同一个稳定状态，不稳定就跳过本轮（60s 后下一轮再看）。
     */
    private boolean judgeA(Long activityId, String r1, String r2, long p, DbState db) {
        if (!Objects.equals(r1, r2)) {
            log.debug("[秒杀巡检] activityId={} 数占位期间库存发生变动（{} → {}），判据 A 本轮跳过（R 与 P 不同源）",
                    activityId, r1, r2);
            return false;
        }
        long r = Long.parseLong(r1);
        long d = db.stock - (r + p);
        if (d == 0) {
            return false;
        }
        // 按「方向」分级而不是按「数量」设阈值：
        // D<0 = 名额多出来了（发出了不存在的名额）——危险一个数量级，一格就报；
        // D>0 = 名额少了（少卖）——不设阈值，因为阈值会把它整个盖掉。
        // 为什么不能设「偏差超过 10% 才报」：50 份的活动容错 5 个名额，等于回补连续失败 1~4 次一声不吭，
        // 而且阈值是两个方向一起容忍的。
        if (d < 0) {
            log.error("[秒杀巡检][异常] activityId={} judge=A level=HIGH R={} P={} S={} sold={} O={} D={} "
                            + "说明=名额偏多（Redis 里多出了不存在的名额，超发方向）",
                    activityId, r, p, db.stock, db.sold, db.orderCount, d);
        } else {
            log.warn("[秒杀巡检][异常] activityId={} judge=A level=LOW R={} P={} S={} sold={} O={} D={} "
                            + "说明=名额偏少（少卖方向）。D 恒定多为「Redis 被清过后重新预热」或「改了配额没重预热」；"
                            + "逐轮增大则说明回补在接连丢名额，应升级处置",
                    activityId, r, p, db.stock, db.sold, db.orderCount, d);
        }
        return true;
    }

    /**
     * 判据 B：占位比订单多、且持续超过阈值 —— <b>抓「回补失败」的主力</b>。
     * <p>
     * 回补丢失（Redis 那一刻不可用 ⇒ INCR 和 DEL 一起没执行）留下的外部可观测状态就是：
     * <b>有人占着名额、没有订单、也没有在途消息</b>。所以判据是 {@code P - O > 0}。
     * <p>
     * 为什么必须带「持续」：正常抢购的在途消息只活毫秒到秒级，不设窗口就会天天误报。
     * 为什么带窗口不会漏：回补丢失是<b>永久</b>的（占位 key 只有回补或 TTL 到期才会消失），
     * 它一定会持续到超过窗口。
     * <p>
     * 额外收益：MQ 积压 / 消费者宕机同样会让这个差值持续 &gt; 0 —— 它顺带就是一个
     * 「消费者还活着吗」的探针。压测期间看到它报警不一定是故障，先看队列深度：
     * 队列深 = 削峰在正常工作，队列浅但差值不动 = 消费者卡死。
     */
    private boolean judgeB(Long activityId, String r, long p, DbState db) {
        long inFlight = p - db.orderCount;
        if (inFlight <= 0) {
            abnormalSince.remove(activityId);
            return false;
        }
        long since = abnormalSince.computeIfAbsent(activityId, k -> System.currentTimeMillis());
        long heldMs = System.currentTimeMillis() - since;
        if (heldMs < IN_FLIGHT_GRACE_MS) {
            return false;
        }
        log.error("[秒杀巡检][异常] activityId={} judge=B level=HIGH R={} P={} S={} sold={} O={} F={} heldMs={} "
                        + "说明=有占位无订单且已持续超过阈值，疑回补丢失 / 占位未释放 / MQ 积压 / 消费者宕机",
                activityId, r, p, db.stock, db.sold, db.orderCount, inFlight, heldMs);
        return true;
    }

    /**
     * DB 侧同一快照下读到的一组值
     *
     * @param stock      秒杀配额 S
     * @param sold       已售（活动表计数）
     * @param orderCount 未取消的秒杀订单数 O
     */
    private record DbState(int stock, long sold, long orderCount) {
    }
}