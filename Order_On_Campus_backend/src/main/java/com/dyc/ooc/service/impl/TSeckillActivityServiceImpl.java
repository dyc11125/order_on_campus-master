package com.dyc.ooc.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.dyc.ooc.domain.dto.SeckillOrderMessage;
import com.dyc.ooc.domain.pojo.TDish;
import com.dyc.ooc.domain.pojo.TSeckillActivity;
import com.dyc.ooc.domain.vo.SeckillActivityVO;
import com.dyc.ooc.mapper.TDishMapper;
import com.dyc.ooc.mapper.TSeckillActivityMapper;
import com.dyc.ooc.mq.SeckillOrderSender;
import com.dyc.ooc.service.TSeckillActivityService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/**
 * 秒杀活动服务实现 —— 秒杀核心链路
 * <p>
 * 设计（面试故事线）：
 * 1. 预热：开抢前把活动库存写入 Redis（定时任务 + 创建活动时主动触发）
 * 2. 抢购：Lua 脚本在 Redis 内原子完成【查库存 → 一人一单占位 → 扣库存】，
 *    不碰 DB，单次请求毫秒级返回 —— 对比普通下单的 DB 原子扣减，
 *    Redis 单线程 + 内存操作扛得住瞬时尖峰
 * 3. 削峰：抢购成功只发一条 MQ 消息就返回，订单落库交给消费者慢慢做
 * 4. 兜底：投递失败/落库失败 → 回补 Redis 库存 + 释放占位（订单从未计入已售，不动 sold）；
 *    订单取消 → 额外补一刀 DB 已售 -1（创建时 incrSold 过，取消要回滚）;
 *    一人一单另有 DB 唯一索引 (seckill_activity_id, user_id, seckill_active) 兜底，
 *    其中 seckill_active 是生成列（已取消的单为 NULL，不占索引槽位，支持取消后重抢）
 * 5. 限流：Semaphore 信号量（单机版令牌桶思想），满则快速失败
 */
@Slf4j
@Service
public class TSeckillActivityServiceImpl extends ServiceImpl<TSeckillActivityMapper, TSeckillActivity>
    implements TSeckillActivityService {

    /** 秒杀库存 key 前缀 */
    public static final String STOCK_KEY_PREFIX = "seckill:stock:";
    /** 一人一单占位 key 前缀 */
    public static final String USER_KEY_PREFIX = "seckill:user:";
    /** key 过期缓冲（活动结束后额外保留 1 小时，之后自动过期不留脏数据） */
    private static final long KEY_TTL_BUFFER_SECONDS = 3600;

    /** 秒杀接口并发信号量：单机限流，超过 300 并发直接快速失败（面试延伸：令牌桶/Redis 分布式限流） */
    private final Semaphore SECKILL_SEMAPHORE = new Semaphore(300);

    @Autowired
    private TSeckillActivityMapper tSeckillActivityMapper;

    @Autowired
    private TDishMapper tDishMapper;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Autowired
    private SeckillOrderSender seckillOrderSender;

    private DefaultRedisScript<Long> seckillLua;
    private DefaultRedisScript<Long> compensateLua;

    @PostConstruct
    public void loadLuaScripts() throws IOException {
        seckillLua = new DefaultRedisScript<>(readScript("lua/seckill.lua"), Long.class);
        compensateLua = new DefaultRedisScript<>(readScript("lua/compensate.lua"), Long.class);
    }

    private String readScript(String path) throws IOException {
        return new String(new ClassPathResource(path).getInputStream().readAllBytes(), StandardCharsets.UTF_8);
    }

    // ==================== 活动管理 ====================

    @Override
    public Page<SeckillActivityVO> listActivities(Integer status, int page, int size, Long currentUserId) {
        LambdaQueryWrapper<TSeckillActivity> wrapper = new LambdaQueryWrapper<>();
        if (status != null) {
            wrapper.eq(TSeckillActivity::getStatus, status);
        }
        wrapper.orderByDesc(TSeckillActivity::getStartTime);
        Page<TSeckillActivity> activityPage = tSeckillActivityMapper.selectPage(new Page<>(page, size), wrapper);

        List<SeckillActivityVO> vos = activityPage.getRecords().stream().map(this::toVO).toList();
        // 「已抢购」标记：登录用户逐条查一人一单占位 key（本页量级几十条，逐条 hasKey 足够；
        // 量再大可用 pipeline 批量查）。占位 key 在订单取消回补时会被删除 → 按钮自动恢复可抢
        if (currentUserId != null) {
            for (SeckillActivityVO vo : vos) {
                vo.setJoined(Boolean.TRUE.equals(stringRedisTemplate.hasKey(
                        USER_KEY_PREFIX + vo.getId() + ":" + currentUserId)));
            }
        }

        Page<SeckillActivityVO> voPage = new Page<>(activityPage.getCurrent(), activityPage.getSize());
        voPage.setTotal(activityPage.getTotal());
        voPage.setRecords(vos);
        return voPage;
    }

    @Override
    public TSeckillActivity createActivity(TSeckillActivity activity) {
        validateActivity(activity);
        if (activity.getSold() == null) {
            activity.setSold(0);
        }
        if (activity.getStatus() == null) {
            activity.setStatus(1);
        }
        save(activity);
        // 临近开抢（60s 内）或已在窗口内 → 立即预热；定时任务会兜底其余情况
        LocalDateTime now = LocalDateTime.now();
        if (now.isAfter(activity.getStartTime().minusSeconds(60)) && now.isBefore(activity.getEndTime())) {
            preheat(activity.getId());
        }
        return activity;
    }

    @Override
    public TSeckillActivity updateActivity(Long id, TSeckillActivity update) {
        TSeckillActivity old = getById(id);
        if (old == null) {
            throw new RuntimeException("活动不存在");
        }
        // 已开始的活动只允许改名称：改价/改库存/改时间会让 Redis 与 DB 账对不上
        if (!LocalDateTime.now().isBefore(old.getStartTime())) {
            old.setName(update.getName());
            updateById(old);
            return old;
        }
        // 未开始：全字段可改
        update.setId(id);
        update.setSold(old.getSold());
        validateActivity(update);
        updateById(update);
        // 未开始的每一次编辑，都让 Redis 里可能存在的旧库存值作废 —— 无条件删掉 key，再按「是否临近开抢」
        // 决定要不要立刻重预热。preheat 是 setIfAbsent（幂等），key 还在就会<b>静默跳过</b>，
        // 而这次编辑改的正是「库存/价格/时间」，旧 key 里的库存值已经作废：
        // 配额 50 改成 100 ⇒ Redis 停在 50，少卖 50 份；反向 100 改成 50 ⇒ 多出 50 个名额。
        // 不一致会一直持续到 key 过期（活动结束 + 1h），不是瞬时抖动。
        //
        // ⚠️ 删 key 必须放在 if 外面。只删「临近开抢」那一支会漏掉一类编辑：把开始时间往后挪的活动
        // 会走出这一支（如「50 份已预热 → 管理员把开抢推到 2 小时后、顺手改成 20 份」），
        // 旧 key 会原封不动留在 Redis 里，而 preheatUpcoming 的 setIfAbsent 同样跳过它 ⇒ 陈旧值留到活动结束。
        // 这条路径是 2026-07-30 实测时被巡检判据 A 抓出来的（R=50 / S=20 / D=-30，level=HIGH）。
        //
        // 为什么删 key 是安全的：活动未开始时 doSeckill 会被 startTime 校验拦下（「活动尚未开始」），
        // 不可能有人抢到 ⇒ 占位 key 数 P 必为 0 ⇒ 删掉库存 key 不会丢任何人的名额。
        stringRedisTemplate.delete(STOCK_KEY_PREFIX + id);
        LocalDateTime now = LocalDateTime.now();
        if (now.isAfter(update.getStartTime().minusSeconds(60)) && now.isBefore(update.getEndTime())) {
            preheat(id);
        }
        return update;
    }

    @Override
    public void disableActivity(Long id) {
        TSeckillActivity activity = getById(id);
        if (activity == null) {
            throw new RuntimeException("活动不存在");
        }
        activity.setStatus(0);
        updateById(activity);
        // 下架立即失效：删除 Redis 库存 key，后续抢购会被"活动已停用"拦截
        stringRedisTemplate.delete(STOCK_KEY_PREFIX + id);
        log.info("[秒杀] 活动 {} 已下架，Redis 库存 key 已删除", id);
    }

    @Override
    public void deleteActivity(Long id) {
        TSeckillActivity activity = getById(id);
        if (activity == null) {
            throw new RuntimeException("活动不存在");
        }
        boolean disabled = activity.getStatus() != null && activity.getStatus() == 0;
        boolean ended = activity.getEndTime() != null && LocalDateTime.now().isAfter(activity.getEndTime());
        if (!disabled && !ended) {
            throw new RuntimeException("活动未结束，请先下架再删除");
        }
        // 只删活动行，历史订单保留：t_order.seckill_activity_id 只是普通列（无外键），
        // 订单列表也不 JOIN 活动表，删活动不影响历史订单展示
        removeById(id);
        // 清理 Redis 残留：库存 key + 该活动全部一人一单占位 key
        stringRedisTemplate.delete(STOCK_KEY_PREFIX + id);
        long removed = deleteKeysByPattern(USER_KEY_PREFIX + id + ":*");
        log.info("[秒杀] 活动 {} 已删除，清理一人一单占位 key {} 个", id, removed);
    }

    /**
     * 按 pattern 渐进式扫描 key：用 SCAN 游标分批遍历替代 KEYS——
     * KEYS 会一次性遍历整个 keyspace 阻塞 Redis 单线程（生产事故常客），SCAN 每次少量返回不阻塞
     * <p>
     * ⚠️ 用 Set 收集不是为了顺手去重，而是必需的：<b>SCAN 不保证不重复返回</b>——遍历期间
     * 哈希表发生 rehash 时，同一个 key 可能被返回多次。不去重的话 size 会把真实数量数多。
     * <p>
     * ⚠️ 同时也<b>没有快照语义</b>：遍历期间新增/删除的 key 返回与否不确定。所以调用方若拿
     * 这个数量去和一个「不同时刻读到的值」做等式比较，必须先确认那个值在遍历期间没变过
     * （见 SeckillReconcileTask 判据 A 的前后双读）。
     */
    private Set<String> scanKeys(String pattern) {
        Set<String> keys = new HashSet<>();
        stringRedisTemplate.execute((RedisCallback<Void>) connection -> {
            ScanOptions options = ScanOptions.scanOptions().match(pattern).count(200).build();
            try (Cursor<byte[]> cursor = connection.scan(options)) {
                while (cursor.hasNext()) {
                    keys.add(new String(cursor.next(), StandardCharsets.UTF_8));
                }
            }
            return null;
        });
        return keys;
    }

    /**
     * 按 pattern 渐进式删除 key
     */
    private long deleteKeysByPattern(String pattern) {
        Set<String> keys = scanKeys(pattern);
        if (!keys.isEmpty()) {
            stringRedisTemplate.delete(keys);
        }
        return keys.size();
    }

    @Override
    public long countPlaceholderKeys(Long activityId) {
        return scanKeys(USER_KEY_PREFIX + activityId + ":*").size();
    }

    /**
     * 活动参数校验：菜品存在且上架、秒杀价低于原价、库存/时间合法
     */
    private void validateActivity(TSeckillActivity activity) {
        TDish dish = tDishMapper.selectById(activity.getDishId());
        if (dish == null || dish.getStatus() != 1) {
            throw new RuntimeException("关联菜品不存在或已下架");
        }
        if (activity.getSeckillPrice() == null || activity.getSeckillPrice().compareTo(BigDecimal.ZERO) <= 0) {
            throw new RuntimeException("秒杀价必须大于 0");
        }
        if (activity.getSeckillPrice().compareTo(dish.getPrice()) >= 0) {
            throw new RuntimeException("秒杀价必须低于原价（当前原价 " + dish.getPrice() + " 元）");
        }
        if (activity.getSeckillStock() == null || activity.getSeckillStock() <= 0) {
            throw new RuntimeException("秒杀库存必须大于 0");
        }
        // 活动配额不能超过菜品当前库存：秒杀订单落库时仍会扣菜品库存，
        // 配额大于菜品库存会让部分抢到的订单必然落库失败
        if (activity.getSeckillStock() > (dish.getStock() == null ? 0 : dish.getStock())) {
            throw new RuntimeException("秒杀库存不能超过菜品当前库存（当前 " + dish.getStock() + "）");
        }
        if (activity.getStartTime() == null || activity.getEndTime() == null
                || !activity.getEndTime().isAfter(activity.getStartTime())) {
            throw new RuntimeException("活动时间不合法：结束时间必须晚于开抢时间");
        }
    }

    // ==================== 库存预热 ====================

    @Override
    public void preheat(Long activityId) {
        TSeckillActivity activity = getById(activityId);
        if (activity == null) {
            return;
        }
        int sold = activity.getSold() == null ? 0 : activity.getSold();
        int remain = Math.max(activity.getSeckillStock() - sold, 0);
        long ttl = Math.max(Duration.between(LocalDateTime.now(), activity.getEndTime()).getSeconds() + KEY_TTL_BUFFER_SECONDS, 60);
        Boolean ok = stringRedisTemplate.opsForValue()
                .setIfAbsent(STOCK_KEY_PREFIX + activityId, String.valueOf(remain), ttl, TimeUnit.SECONDS);
        log.info("[秒杀] 预热活动 {}: 库存={}, ttl={}s, {}", activityId, remain, ttl,
                Boolean.TRUE.equals(ok) ? "已写入" : "key 已存在，跳过（幂等）");
    }

    @Override
    public void preheatUpcoming() {
        try {
            LambdaQueryWrapper<TSeckillActivity> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(TSeckillActivity::getStatus, 1);
            wrapper.le(TSeckillActivity::getStartTime, LocalDateTime.now().plusSeconds(60));
            wrapper.gt(TSeckillActivity::getEndTime, LocalDateTime.now());
            List<TSeckillActivity> activities = list(wrapper);
            for (TSeckillActivity activity : activities) {
                try {
                    preheat(activity.getId());
                } catch (Exception e) {
                    log.error("[秒杀] 预热活动 {} 失败", activity.getId(), e);
                }
            }
        } catch (Exception e) {
            log.error("[秒杀] 预热扫描失败", e);
        }
    }

    // ==================== 抢购核心 ====================

    @Override
    public String doSeckill(Long activityId, Long userId, String pickupTimeSlot, String remark, String paymentMethod) {
        // 1. 接口级限流：信号量满 → 快速失败，保护下游（DB/MQ）
        if (!SECKILL_SEMAPHORE.tryAcquire()) {
            throw new RuntimeException("当前抢购人数过多，请稍后再试");
        }
        try {
            // 2. 活动状态校验（DB 查一次，仅一次，量小可接受）
            TSeckillActivity activity = getById(activityId);
            if (activity == null) {
                throw new RuntimeException("秒杀活动不存在");
            }
            if (activity.getStatus() == null || activity.getStatus() != 1) {
                throw new RuntimeException("活动已停用");
            }
            LocalDateTime now = LocalDateTime.now();
            if (now.isBefore(activity.getStartTime())) {
                throw new RuntimeException("活动尚未开始");
            }
            if (now.isAfter(activity.getEndTime())) {
                throw new RuntimeException("活动已结束");
            }

            // 3. Lua 原子预扣 + 一人一单（不碰 DB，毫秒级）
            long result = executeSeckillLua(activity, userId);
            if (result == -3) {
                // 库存 key 不存在（如后端重启后 Redis 丢失）：补预热后重试一次
                log.warn("[秒杀] 活动 {} 未预热，补预热后重试", activityId);
                preheat(activityId);
                result = executeSeckillLua(activity, userId);
            }
            if (result == -1) {
                throw new RuntimeException("手慢了，套餐已抢光");
            }
            if (result == -2) {
                throw new RuntimeException("每人限抢一份，您已参与过该活动");
            }
            if (result == -3) {
                throw new RuntimeException("活动未开始或已结束");
            }

            // 4. MQ 异步下单（削峰）：投递失败立即回补，保证不丢名额
            boolean sent = seckillOrderSender.send(new SeckillOrderMessage(
                    activityId, userId, pickupTimeSlot, remark, paymentMethod));
            if (!sent) {
                compensate(activityId, userId);
                throw new RuntimeException("系统繁忙，请稍后再试");
            }
            log.info("[秒杀] 用户 {} 抢购活动 {} 成功，剩余 {}，消息已投递", userId, activityId, result);
            return "抢购成功，订单生成中，请到「我的订单」查看并支付";
        } finally {
            SECKILL_SEMAPHORE.release();
        }
    }

    /**
     * 执行抢购 Lua 脚本
     *
     * @return -1 库存不足 / -2 已抢过 / -3 未预热 / >=0 剩余库存
     */
    private long executeSeckillLua(TSeckillActivity activity, Long userId) {
        String stockKey = STOCK_KEY_PREFIX + activity.getId();
        String userKey = USER_KEY_PREFIX + activity.getId() + ":" + userId;
        long ttl = Math.max(Duration.between(LocalDateTime.now(), activity.getEndTime()).getSeconds()
                + KEY_TTL_BUFFER_SECONDS, 60);
        Long result = stringRedisTemplate.execute(seckillLua, Arrays.asList(stockKey, userKey), String.valueOf(ttl));
        return result == null ? -3 : result;
    }

    // ==================== 回补 ====================

    @Override
    public void compensate(Long activityId, Long userId) {
        try {
            stringRedisTemplate.execute(compensateLua,
                    Arrays.asList(STOCK_KEY_PREFIX + activityId, USER_KEY_PREFIX + activityId + ":" + userId));
            // 注意：只回补 Redis，不碰 DB 已售 —— 走到这里说明订单从未落库成功，
            // 创建时的 incrSold 也没执行过，减了反而把已售数多扣（修复：取消场景见 compensateOnCancel）
            log.info("[秒杀] 回补完成: activityId={}, userId={}（Redis 库存+占位，订单未落库不动已售）", activityId, userId);
        } catch (Exception e) {
            log.error("[秒杀] 回补失败: activityId={}, userId={}", activityId, userId, e);
        }
    }

    @Override
    public void compensateOnCancel(Long activityId, Long userId) {
        compensate(activityId, userId);
        // 取消场景专用：订单创建时 incrSold 过（已售 +1），取消要回滚，否则已售数虚高、剩余数虚低
        tSeckillActivityMapper.decrSold(activityId);
        log.info("[秒杀] 回补完成: activityId={}, userId={}（Redis 库存+占位 + DB 已售-1）", activityId, userId);
    }

    // ==================== VO 组装 ====================

    private SeckillActivityVO toVO(TSeckillActivity activity) {
        SeckillActivityVO vo = new SeckillActivityVO();
        vo.setId(activity.getId());
        vo.setName(activity.getName());
        vo.setDishId(activity.getDishId());
        vo.setSeckillPrice(activity.getSeckillPrice());
        vo.setSeckillStock(activity.getSeckillStock());
        vo.setSold(activity.getSold() == null ? 0 : activity.getSold());
        vo.setStatus(activity.getStatus());
        vo.setStartTime(activity.getStartTime());
        vo.setEndTime(activity.getEndTime());
        vo.setStartTimeMillis(toMillis(activity.getStartTime()));
        vo.setEndTimeMillis(toMillis(activity.getEndTime()));
        vo.setServerTimeMillis(System.currentTimeMillis());

        TDish dish = tDishMapper.selectById(activity.getDishId());
        if (dish != null) {
            vo.setDishName(dish.getName());
            vo.setDishImage(dish.getImage());
            vo.setOriginalPrice(dish.getPrice());
            vo.setWindowId(dish.getWindowId());
        }

        // 实时剩余：Redis 优先（预热后的权威数据），未预热回退 DB 口径
        String redisStock = stringRedisTemplate.opsForValue().get(STOCK_KEY_PREFIX + activity.getId());
        int remaining = redisStock != null
                ? Integer.parseInt(redisStock)
                : Math.max(activity.getSeckillStock() - vo.getSold(), 0);
        vo.setRemaining(remaining);
        // 已预热状态：库存 key 存在即已预热（预热幂等，一次即可，无需重复点击）
        vo.setPreheated(redisStock != null);
        // 默认未抢过；登录用户由 listActivities 逐条查占位 key 覆写
        vo.setJoined(false);

        vo.setStatusText(statusText(activity));
        return vo;
    }

    private String statusText(TSeckillActivity activity) {
        if (activity.getStatus() == null || activity.getStatus() != 1) {
            return "已停用";
        }
        LocalDateTime now = LocalDateTime.now();
        if (now.isBefore(activity.getStartTime())) {
            return "未开始";
        }
        if (now.isAfter(activity.getEndTime())) {
            return "已结束";
        }
        return "进行中";
    }

    private Long toMillis(LocalDateTime time) {
        return time == null ? null : time.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }
}
