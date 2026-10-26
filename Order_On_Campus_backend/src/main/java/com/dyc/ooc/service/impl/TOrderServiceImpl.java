package com.dyc.ooc.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.dyc.ooc.domain.vo.AlipayTradeVO;
import com.dyc.ooc.domain.vo.OrderDetailVO;
import com.dyc.ooc.domain.vo.OrderListVO;
import com.dyc.ooc.domain.vo.OrderSubmitVO;
import com.dyc.ooc.domain.vo.WsMessageVO;
import com.dyc.ooc.domain.pojo.*;
import com.dyc.ooc.mapper.*;
import com.dyc.ooc.mq.OrderDelaySender;
import com.dyc.ooc.service.AlipayService;
import com.dyc.ooc.service.TNotificationService;
import com.dyc.ooc.service.TOrderService;
import com.dyc.ooc.service.TSeckillActivityService;
import com.dyc.ooc.websocket.WebSocketSessionManager;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
* @author dyc
* @description 针对表【t_order(订单表)】的数据库操作Service实现
* @createDate 2026-06-15 18:44:50
*/
@Slf4j
@Service
public class TOrderServiceImpl extends ServiceImpl<TOrderMapper, TOrder>
    implements TOrderService{

    @Autowired
    private TOrderMapper tOrderMapper;

    /**
     * 支付宝网关适配器
     * <p>
     * 这里能直接注入而不会形成循环依赖，正是因为 {@code AlipayServiceImpl} 只依赖 AlipayConfig、
     * 不注入任何业务 Service ——「适配器只做翻译、不做编排」的设计在这里兑现：
     * 业务侧要调 {@code closeTrade} / {@code queryTrade}，而支付宝侧不需要反过来调业务。
     */
    @Autowired
    private AlipayService alipayService;

    @Autowired
    private TOrderDetailMapper tOrderDetailMapper;

    @Autowired
    private TDishMapper tDishMapper;

    @Autowired
    private TUserMapper tUserMapper;

    @Autowired
    private TWindowMapper tWindowMapper;

    @Autowired
    private TCanteenMapper tCanteenMapper;

    @Autowired
    private TCartMapper tCartMapper;

    @Autowired
    private TNotificationService tNotificationService;

    @Autowired
    private TSeckillActivityMapper tSeckillActivityMapper;

    @Autowired
    private TSeckillActivityService tSeckillActivityService;

    @Autowired
    private WebSocketSessionManager wsSessionManager;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Autowired(required = false)
    private OrderDelaySender orderDelaySender;

    @Override
    @Transactional
    public OrderSubmitVO submitOrder(Long userId, Long windowId, List<Map<String, Object>> items,
                                      String pickupTimeSlot, String remark, String paymentMethod) {
        return createOrder(userId, windowId, items, pickupTimeSlot, remark, paymentMethod, true, null, null);
    }

    /**
     * 创建秒杀订单（MQ 消费者异步调用）
     * <p>
     * 复用普通下单链路，但单价用活动秒杀价覆盖、数量固定 1、订单标记秒杀活动。
     * 抛异常场景（菜品库存不足 / 一人一单唯一索引撞）由调用方回补 Redis。
     */
    @Override
    @Transactional
    public OrderSubmitVO createSeckillOrder(Long activityId, Long userId, String pickupTimeSlot,
                                            String remark, String paymentMethod) {
        TSeckillActivity activity = tSeckillActivityMapper.selectById(activityId);
        if (activity == null) {
            throw new RuntimeException("秒杀活动不存在");
        }
        TDish dish = tDishMapper.selectById(activity.getDishId());
        if (dish == null || dish.getStatus() != 1) {
            throw new RuntimeException("活动菜品不存在或已下架");
        }
        List<Map<String, Object>> items = new ArrayList<>();
        Map<String, Object> item = new HashMap<>();
        item.put("dishId", activity.getDishId());
        item.put("quantity", 1);
        items.add(item);
        OrderSubmitVO vo = createOrder(userId, dish.getWindowId(), items,
                pickupTimeSlot, remark, paymentMethod, false, activityId, activity.getSeckillPrice());
        // 订单创建成功 → 活动已售 +1（与订单插入同一事务）
        tSeckillActivityMapper.incrSold(activityId);
        return vo;
    }

    @Override
    @Transactional
    public List<OrderSubmitVO> batchSubmit(Long userId, List<Map<String, Object>> items,
                                            String pickupTimeSlot, String remark, String paymentMethod) {
        if (items == null || items.isEmpty()) {
            throw new RuntimeException("订单菜品不能为空");
        }
        // 1. 查出所有菜品，按窗口分组
        Map<Long, List<Map<String, Object>>> windowGroups = new LinkedHashMap<>();
        for (Map<String, Object> item : items) {
            Long dishId = Long.valueOf(item.get("dishId").toString());
            TDish dish = tDishMapper.selectById(dishId);
            if (dish == null || dish.getStatus() != 1) {
                throw new RuntimeException("菜品[" + dishId + "]不存在或已下架");
            }
            windowGroups.computeIfAbsent(dish.getWindowId(), k -> new ArrayList<>()).add(item);
        }
        // 2. 每个窗口创建一个订单
        List<OrderSubmitVO> result = new ArrayList<>();
        for (Map.Entry<Long, List<Map<String, Object>>> entry : windowGroups.entrySet()) {
            result.add(createOrder(userId, entry.getKey(), entry.getValue(),
                    pickupTimeSlot, remark, paymentMethod, false, null, null));
        }
        // 3. 批量清空购物车
        if (!windowGroups.isEmpty()) {
            LambdaQueryWrapper<TCart> cartWrapper = new LambdaQueryWrapper<>();
            cartWrapper.eq(TCart::getUserId, userId).in(TCart::getWindowId, windowGroups.keySet());
            tCartMapper.delete(cartWrapper);
        }
        return result;
    }

    /**
     * 支持的支付方式白名单
     * <p>
     * 目前只有支付宝。微信支付需要商户号 + 企业资质，个人申请不下来——不是"暂时没做"，
     * 是客观做不了。UI 上的微信选项与这条白名单同批删除，不留"能选但是假的"。
     */
    private static final String PAYMENT_METHOD_ALIPAY = "alipay";

    /**
     * 待支付窗口：下单后多久没付款就算超时。
     * <p>
     * 15 分钟取的是点餐场景的常规值，而不是拍脑袋定的短——它是三条线共同的结果：
     * <ol>
     *   <li><b>原来的 24 小时不合理</b>：饭都凉了还挂着"待支付"，而且这段时间里菜品库存
     *       一直被这笔单占着（超时取消是要回补库存的），等于一个人挂单全窗口锁库存。</li>
     *   <li><b>支付宝沙箱对 {@code timeout_express} 有 900 分钟（15 小时）硬上限</b>，超了直接
     *       INVALID_PARAMETER、收银台打不开；而 {@code timeout_express} 是按订单<b>剩余</b>
     *       时间算的（见 AlipayServiceImpl），窗口只要超过 15h，订单在最早那几个小时里必然付不了款。</li>
     *   <li><b>必须短于支付宝侧的交易有效期</b>：超时取消时要能调 closeTrade 把那笔交易关掉。
     *       本地取消得比支付宝自动关单早，否则用户还能在一个"本地已经不存在"的订单上继续付款。</li>
     * </ol>
     * ⚠️ <b>改这个值必须同步改 RabbitMQConfig.orderDelayQueue() 的 x-message-ttl</b>——
     * 一个决定"本地几点算过期"，一个决定"几点发消息来取消"。消费端不看 payExpireTime，
     * 只认消息到达（见 OrderTimeoutConsumer），所以两者错开就会出现订单卡在待支付、
     * 或用户还能付款就被提前取消。两处都写成硬编码是<b>有意的</b>：
     * x-message-ttl 是队列属性，队列已存在就不会重建，做成配置项改了不生效，
     * 反而会让人以为改成功了——宁可让它改不动得很显眼。
     */
    private static final long PAY_TIMEOUT_MILLIS = 15 * 60 * 1000L;

    /**
     * 创建单个订单（内部复用方法，普通下单与秒杀下单共用）
     * @param clearCart 是否单独清空购物车（batchSubmit统一清空，submitOrder各自清空）
     * @param seckillActivityId 秒杀活动ID（普通订单传 null）
     * @param seckillPrice 秒杀价（非 null 时覆盖菜品原价，普通订单传 null）
     */
    private OrderSubmitVO createOrder(Long userId, Long windowId, List<Map<String, Object>> items,
                                       String pickupTimeSlot, String remark, String paymentMethod,
                                       boolean clearCart, Long seckillActivityId, BigDecimal seckillPrice) {
        // ========== 支付方式白名单：只认 alipay，其余（含 null / 空串 / wechat）一律拒绝 ==========
        //
        // 为什么卡在这里而不是各个 Controller：普通下单、批量拆单、秒杀 MQ 落库三条路
        // 最终都汇到 createOrder。设一道卡就够；散在三个入口各写一遍，早晚漂移。
        //
        // 为什么"报错"而不是"静默改成 alipay"：这个值由客户端传入，决定订单绑到哪条支付通道。
        // 客户端传来的值应当被**校验**、不该被**悄悄纠正**——静默兜底会把前端的 bug 变成不可见的
        // （UI 上早就不提供微信了，但代码某个角落还在传 wechat，你永远不会知道），
        // 而且将来真接入第二条通道时，被静默路由过去的订单就是资损。
        // 秒杀那条路上抛异常会触发回补（释放 Redis 库存 + 一人一单占位）——正是这里想要的结果。
        //
        // 边界：本校验只管"新增"。库里还留着改造前写进去的 8 行 wechat 与 2 行 NULL，
        // 那是白名单生效之前的存量，不回填（也不该回填——那是改写历史，不是修 bug）。
        if (paymentMethod == null || !PAYMENT_METHOD_ALIPAY.equals(paymentMethod.trim())) {
            throw new RuntimeException("不支持的支付方式：" + paymentMethod);
        }

        BigDecimal totalAmount = BigDecimal.ZERO;
        List<TOrderDetail> orderDetails = new ArrayList<>();

        for (Map<String, Object> item : items) {
            Long dishId = Long.valueOf(item.get("dishId").toString());
            Integer quantity = (Integer) item.get("quantity");
            if (quantity == null || quantity <= 0) {
                throw new RuntimeException("菜品数量必须大于0");
            }
            TDish dish = tDishMapper.selectById(dishId);
            if (dish == null || dish.getStatus() != 1) {
                throw new RuntimeException("菜品[" + dishId + "]不存在或已下架");
            }
            if (!dish.getWindowId().equals(windowId)) {
                throw new RuntimeException("菜品[" + dish.getName() + "]不属于该窗口");
            }
            // 原子化扣减库存，防超卖
            int updated = tDishMapper.reduceStock(dishId, quantity);
            if (updated == 0) {
                // 重新查询获取最新库存（用于错误提示）
                TDish fresh = tDishMapper.selectById(dishId);
                int currentStock = fresh != null ? fresh.getStock() : 0;
                throw new RuntimeException("菜品[" + dish.getName() + "]库存不足，当前库存：" + currentStock);
            }

            // 秒杀订单按活动价计价，普通订单按原价
            BigDecimal unitPrice = seckillPrice != null ? seckillPrice : dish.getPrice();
            BigDecimal subtotal = unitPrice.multiply(BigDecimal.valueOf(quantity));
            totalAmount = totalAmount.add(subtotal);
            TOrderDetail detail = new TOrderDetail();
            detail.setDishId(dishId);
            detail.setDishName(dish.getName());
            detail.setDishImage(dish.getImage());
            detail.setDishPrice(unitPrice);
            detail.setQuantity(quantity);
            detail.setSubtotal(subtotal);
            orderDetails.add(detail);
        }

        String orderNo = generateOrderNo();
        String pickupNo = generatePickupNo(windowId);

        TOrder order = new TOrder();
        order.setOrderNo(orderNo);
        order.setUserId(userId);
        order.setWindowId(windowId);
        order.setSeckillActivityId(seckillActivityId);
        order.setPickupNo(pickupNo);
        order.setPickupTimeSlot(pickupTimeSlot);
        order.setStatus(0);
        order.setTotalAmount(totalAmount);
        // 写常量而不是原样透传入参：上面白名单用的 trim() 允许带空格，写库统一成规范值，
        // 免得库里同时存在 "alipay" 和 " alipay" 两个"看起来一样"的值
        order.setPaymentMethod(PAYMENT_METHOD_ALIPAY);
        order.setRemark(remark);
        Date now = new Date();
        order.setCreateTime(now);
        order.setPayExpireTime(new Date(now.getTime() + PAY_TIMEOUT_MILLIS));
        tOrderMapper.insert(order);

        for (TOrderDetail detail : orderDetails) {
            detail.setOrderId(order.getId());
            tOrderDetailMapper.insert(detail);
        }

        if (clearCart) {
            LambdaQueryWrapper<TCart> cartWrapper = new LambdaQueryWrapper<>();
            cartWrapper.eq(TCart::getUserId, userId).eq(TCart::getWindowId, windowId);
            tCartMapper.delete(cartWrapper);
        }

        // 每个订单都发 MQ
        if (orderDelaySender != null) {
            orderDelaySender.sendOrderTimeoutMessage(order.getId());
        } else {
            log.warn("[Order] RabbitMQ 未启用，订单 {} 不会自动超时取消", order.getId());
        }

        OrderSubmitVO vo = new OrderSubmitVO();
        vo.setOrderId(order.getId());
        vo.setOrderNo(orderNo);
        vo.setPickupNo(pickupNo);
        vo.setTotalAmount(totalAmount);
        vo.setStatus(0);
        vo.setStatusText(getStatusText(0));
        vo.setPickupTimeSlot(pickupTimeSlot);
        vo.setCreateTime(order.getCreateTime());
        vo.setPayExpireTime(order.getPayExpireTime());
        TWindow orderWindow = tWindowMapper.selectById(windowId);
        vo.setWindowName(orderWindow != null ? orderWindow.getName() : "窗口");
        List<OrderSubmitVO.OrderItemInfo> itemInfos = orderDetails.stream()
            .map(d -> new OrderSubmitVO.OrderItemInfo(d.getDishName(), d.getQuantity(), d.getSubtotal()))
            .collect(Collectors.toList());
        vo.setItems(itemInfos);
        return vo;
    }

    @Override
    public Page<OrderListVO> listByStudent(Long userId, Integer status, int page, int size) {
        LambdaQueryWrapper<TOrder> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TOrder::getUserId, userId);
        if (status != null) {
            wrapper.eq(TOrder::getStatus, status);
        }
        wrapper.orderByDesc(TOrder::getCreateTime);
        return queryOrderList(tOrderMapper.selectPage(new Page<>(page, size), wrapper));
    }

    @Override
    public Page<OrderListVO> listByAdmin(Long windowId, Integer status, String timeSlot,
                                          Boolean accepted, int page, int size) {
        LambdaQueryWrapper<TOrder> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TOrder::getWindowId, windowId);
        if (status != null) {
            wrapper.eq(TOrder::getStatus, status);
        }
        if (status != null && status == 1 && accepted != null) {
            if (accepted) {
                wrapper.isNotNull(TOrder::getAcceptTime);
            } else {
                wrapper.isNull(TOrder::getAcceptTime);
            }
        }
        if (timeSlot != null && !timeSlot.isEmpty()) {
            wrapper.eq(TOrder::getPickupTimeSlot, timeSlot);
        }
        wrapper.orderByDesc(TOrder::getCreateTime);
        return queryOrderList(tOrderMapper.selectPage(new Page<>(page, size), wrapper));
    }

    @Override
    public OrderDetailVO getOrderDetail(Long orderId) {
        TOrder order = tOrderMapper.selectById(orderId);
        if (order == null) {
            throw new RuntimeException("订单不存在");
        }

        OrderDetailVO vo = new OrderDetailVO();
        vo.setOrderId(order.getId());
        vo.setOrderNo(order.getOrderNo());
        vo.setPickupNo(order.getPickupNo());
        vo.setStatus(order.getStatus());
        vo.setStatusText(getStatusText(order.getStatus()));
        vo.setTotalAmount(order.getTotalAmount());
        vo.setPaymentMethod(order.getPaymentMethod());
        vo.setPickupTimeSlot(order.getPickupTimeSlot());
        vo.setRemark(order.getRemark());
        vo.setPayExpireTime(order.getPayExpireTime());

        // 学生信息
        TUser user = tUserMapper.selectById(order.getUserId());
        OrderDetailVO.StudentInfo studentInfo = new OrderDetailVO.StudentInfo();
        studentInfo.setName(user != null ? user.getUsername() : "未知");
        studentInfo.setStudentId(user != null ? user.getUserId() : "未知");
        vo.setStudentInfo(studentInfo);

        // 窗口信息
        TWindow window = tWindowMapper.selectById(order.getWindowId());
        OrderDetailVO.WindowInfo windowInfo = new OrderDetailVO.WindowInfo();
        windowInfo.setId(window != null ? window.getId() : null);
        windowInfo.setName(window != null ? window.getName() : "未知窗口");
        if (window != null) {
            TCanteen canteen = tCanteenMapper.selectById(window.getCanteenId());
            windowInfo.setCanteenName(canteen != null ? canteen.getName() : "未知食堂");
        }
        vo.setWindowInfo(windowInfo);

        // 订单明细
        LambdaQueryWrapper<TOrderDetail> detailWrapper = new LambdaQueryWrapper<>();
        detailWrapper.eq(TOrderDetail::getOrderId, orderId);
        List<TOrderDetail> details = tOrderDetailMapper.selectList(detailWrapper);
        List<OrderDetailVO.OrderItem> items = details.stream().map(d -> {
            OrderDetailVO.OrderItem item = new OrderDetailVO.OrderItem();
            item.setDishName(d.getDishName());
            item.setDishImage(d.getDishImage());
            item.setDishPrice(d.getDishPrice());
            item.setQuantity(d.getQuantity());
            item.setSubtotal(d.getSubtotal());
            return item;
        }).collect(Collectors.toList());
        vo.setItems(items);

        // 时间线
        vo.setTimeline(buildTimeline(order));

        return vo;
    }

    @Override
    public TOrder getByOrderNo(String orderNo) {
        LambdaQueryWrapper<TOrder> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TOrder::getOrderNo, orderNo);
        return tOrderMapper.selectOne(wrapper);
    }

    /**
     * 为什么是 REQUIRES_NEW 而不是默认的 REQUIRED
     * <p>
     * 这个方法现在有两个调用方处在<b>别人开好的事务里</b>：取消订单（cancelOrder）和
     * MQ 超时消费者（handleOrderTimeout），后者本身带 {@code @Transactional}。
     * <p>
     * 如果是 REQUIRED，内层方法一旦抛异常（比如金额对不上），Spring 会把<b>外层事务</b>
     * 标记成 rollback-only。外层再用 try-catch 把异常吞掉也没用——提交时照样抛
     * {@code UnexpectedRollbackException}，而且异常发生在方法返回之后，堆栈里看不到
     * 真正的原因，属于典型"莫名其妙回滚"的疑难 bug。
     * <p>
     * 换成 REQUIRES_NEW 后，支付落库自成一个独立事务：成了就落，败了只回滚自己，
     * 外层照常提交或回滚，互不牵连。语义上也更对——<b>支付结果是资金事实的记账，
     * 不该被任何外层业务流程的成败连带回滚</b>。
     * <p>
     * 代价：嵌套期间会多占用一个数据库连接（外层挂起、内层新开）。
     * 本项目超时取消的并发量远达不到连接池上限（Druid max-active=20），可以接受。
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean markPaidByAlipay(Long orderId, String alipayTradeNo, String totalAmount) {
        TOrder order = tOrderMapper.selectById(orderId);
        if (order == null) {
            throw new RuntimeException("订单不存在");
        }

        // ========== 1. 金额校验：先立规矩再动手 ==========
        // 验签通过只证明「这条通知确实来自支付宝」，不证明「金额对得上」。
        // 少了这一步，本地订单金额一旦被改错，就会按错误的金额发货。
        // 比较一律用 BigDecimal.compareTo：
        //   不用 equals —— BigDecimal("1.0").equals(BigDecimal("1.00")) 是 false（精度参与比较）
        //   不用 double —— 0.1 + 0.2 != 0.3 在钱的场景里是真会出事的
        BigDecimal paid;
        try {
            paid = new BigDecimal(totalAmount);
        } catch (NumberFormatException | NullPointerException e) {
            throw new RuntimeException("支付宝返回的支付金额格式非法：" + totalAmount);
        }
        if (order.getTotalAmount() == null || paid.compareTo(order.getTotalAmount()) != 0) {
            // 金额不一致属于必须人工介入的异常，不能静默放过：
            // 抛出去让调用方回 failure，支付宝会按 4m/10m/… 重试 25 小时，给排查留出时间窗口。
            throw new RuntimeException(String.format("支付金额与订单金额不一致，拒绝落库：订单 %s 应付 %s，实付 %s",
                    order.getOrderNo(), order.getTotalAmount(), totalAmount));
        }

        // ========== 2. 已取消订单收到支付成功：只告警、不落库 ==========
        // 走到这里说明「关单没拦住」——取消时调 alipay.trade.close 失败被吞掉了（见 AlipayServiceImpl.closeTrade）。
        // 拒绝落库是对的：订单已取消、库存也已回补，再标成已支付等于凭空发货。
        // 但钱确实被收了，必须留下可追查的痕迹，人工去支付宝商家后台按 out_trade_no 原路退款。
        if (order.getStatus() == 4) {
            log.error("[Alipay] 异常：订单已取消，却收到支付成功结果！orderNo={} tradeNo={} 实付={} 需人工确认退款",
                    order.getOrderNo(), alipayTradeNo, totalAmount);
            return false;
        }

        // ========== 3. 幂等落库：靠数据库条件更新，而不是"先查后改" ==========
        // 异步通知与主动查询会并发到达，同一条支付结果可能被处理多次；
        // 支付宝在没收到 success 时也会按 4m/10m/… 重试 25 小时。
        // 写成 UPDATE … WHERE id=? AND status=0，把"是否该处理"交给数据库原子判定：
        // 先查(status==0)再改的写法在并发下两个线程都能通过检查，会重复推送、重复通知管理员。
        LambdaUpdateWrapper<TOrder> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(TOrder::getId, orderId)
                .eq(TOrder::getStatus, 0)
                .set(TOrder::getStatus, 1)
                .set(TOrder::getPaymentMethod, "alipay")
                .set(TOrder::getAlipayTradeNo, alipayTradeNo)
                .set(TOrder::getPayTime, new Date());
        int updated = tOrderMapper.update(null, updateWrapper);
        if (updated == 0) {
            // 没更新到行 = 状态已经不是 0 了，另一个入口抢先落库（或订单刚被取消），本次幂等命中
            log.info("[Alipay] 幂等命中，跳过落库 orderNo={} tradeNo={}", order.getOrderNo(), alipayTradeNo);
            return false;
        }

        // 内存里的 order 还是旧状态，同步一下供下面的推送使用，避免推送里带着 status=0
        order.setStatus(1);
        order.setPaymentMethod("alipay");
        order.setAlipayTradeNo(alipayTradeNo);
        order.setPayTime(new Date());

        // ========== 4. 通知管理员（与原先"下单即支付"时的推送保持一致）==========
        // 已知取舍：这条推送在事务提交之前发出，若提交失败，管理员会收到一条"并不存在"的新订单提示。
        // 严格做法是用 TransactionSynchronization#afterCommit 挪到提交之后——
        // 本项目沿用既有代码的写法（原 payOrder 也是这个顺序），登记为已知优化点。
        TWindow win = tWindowMapper.selectById(order.getWindowId());
        String winName = win != null ? win.getName() : "窗口";
        TUser payer = tUserMapper.selectById(order.getUserId());
        String payerName = payer != null ? payer.getUsername() : "学生";
        pushToAdmin(order, "NEW_ORDER", "新订单",
            "收到新订单：" + payerName + " 在" + winName + "下单 ¥" + order.getTotalAmount() + "，取餐号 " + order.getPickupNo());

        log.info("[Alipay] 支付落库成功 orderNo={} tradeNo={} 实付={}", order.getOrderNo(), alipayTradeNo, totalAmount);
        return true;
    }

    @Override
    @Transactional
    public boolean cancelOrder(Long orderId, Long userId, String reason) {
        TOrder order = validateOrderOwnership(orderId, userId);
        if (order.getStatus() == 3 || order.getStatus() == 4) {
            throw new RuntimeException("订单状态不允许取消，当前状态：" + getStatusText(order.getStatus()));
        }

        // ========== 补单检查：取消是不可逆的，动手前先确认这单没付过 ==========
        // 场景：用户在收银台付完款，但既没跳回来（主动查询没被触发）、异步通知也到不了
        // （本地 localhost 收不到），本地看状态仍是「待支付」。直接取消 = 钱收了、单没了。
        // 所以这里先反向问一次支付宝。
        AlipayTradeVO trade = null;
        boolean queried = false;
        try {
            trade = alipayService.queryTrade(order.getOrderNo());
            queried = true;
        } catch (Exception e) {
            // 查询失败（网络不通等）时按"未支付"继续取消，已知取舍：
            // 订单卡死在待支付是确定性的损害（MQ 消息已 ack、不会重试，订单会永远躺着），
            // 而"付了却被取消"是概率性的、且还有日志可追。
            // 严格做法是不取消、让消息重回队列重试，但要额外设计重试上限防止打爆队列。
            log.error("[Order] 取消前查询支付宝失败，按未支付处理继续取消 orderNo={}", order.getOrderNo(), e);
        }

        if (queried && trade.isPaid()) {
            // 订单其实已经付过了 → 不取消，改为补齐落库。
            // 注意这里是**正常返回**而不是抛异常：落库动作要和本事务一起提交，
            // 抛出去会把刚落库的支付记录一并回滚掉，反而把账丢了。
            //
            // 另外这里是**类内自调用**，不经过 Spring 事务代理，所以 markPaidByAlipay 上的
            // REQUIRES_NEW 在这一处不生效，它会跟着本方法的事务一起提交。这里是刻意的：
            // 落库是取消流程的最后一步，紧接着就 return，两者同生共死最省事；
            // 真正需要独立事务的是 MQ 消费者那条路径（见类内说明）。
            // 若将来在本调用之后还要写别的库，就得改成注入自身代理或拆到独立 Bean。
            markPaidByAlipay(order.getId(), trade.getTradeNo(), trade.getTotalAmount());
            log.warn("[Order] 订单实际已支付，取消请求已转为落库 orderNo={} tradeNo={}",
                    order.getOrderNo(), trade.getTradeNo());
            return false;
        }

        // 关掉支付宝侧的交易，否则本地取消了、用户还能在收银台继续付。
        // 交易不存在时不必调（订单从未发起过支付，close 必然返回 ACQ.TRADE_NOT_EXIST，白跑一趟）；
        // 查询失败时则调一次做尽力而为的兜底。
        if (!queried || trade.isExists()) {
            alipayService.closeTrade(order.getOrderNo());
        }

        // 恢复库存
        restoreStock(orderId);
        // 秒杀订单取消 → 回补 Redis 库存 + 释放一人一单占位 + DB 已售 -1（取消专用回补）
        if (order.getSeckillActivityId() != null) {
            tSeckillActivityService.compensateOnCancel(order.getSeckillActivityId(), order.getUserId());
        }

        order.setStatus(4);
        order.setCancelTime(new Date());
        order.setCancelReason(reason);
        tOrderMapper.updateById(order);

        // 通知管理员
        TUser cancelUser = tUserMapper.selectById(userId);
        String cancelStudentName = cancelUser != null ? cancelUser.getUsername() : "学生";
        pushToAdmin(order, "ORDER_CANCELLED", "订单已取消",
            cancelStudentName + " 取消了订单 " + order.getOrderNo() + "，原因：" + (reason != null ? reason : "无"));
        return true;
    }

    @Override
    @Transactional
    public void startPrepare(Long orderId) {
        TOrder order = tOrderMapper.selectById(orderId);
        if (order == null) {
            throw new RuntimeException("订单不存在");
        }
        if (order.getStatus() != 1) {
            throw new RuntimeException("订单状态不允许此操作，当前状态：" + getStatusText(order.getStatus()));
        }
        order.setAcceptTime(new Date());
        tOrderMapper.updateById(order);

        // 创建通知
        TWindow window = tWindowMapper.selectById(order.getWindowId());
        String windowName = window != null ? window.getName() : "未知窗口";
        saveNotification(order.getUserId(), orderId, "订单已接单",
            "您的订单" + order.getOrderNo() + "已被" + windowName + "接单，正在制作中", "order_status");

        // WebSocket 推送
        pushToUser(order, 1, "商家已接单", "您的订单已被" + windowName + "接单，正在制作中");
    }

    @Override
    @Transactional
    public void finishOrder(Long orderId) {
        TOrder order = tOrderMapper.selectById(orderId);
        if (order == null) {
            throw new RuntimeException("订单不存在");
        }
        if (order.getStatus() != 1) {
            throw new RuntimeException("订单状态不允许此操作，当前状态：" + getStatusText(order.getStatus()));
        }
        order.setStatus(2);
        order.setFinishTime(new Date());
        tOrderMapper.updateById(order);

        // 查窗口名
        TWindow window = tWindowMapper.selectById(order.getWindowId());
        String windowName = window != null ? window.getName() : "未知窗口";

        // 创建数据库通知
        saveNotification(order.getUserId(), orderId, "订单制作完成",
            "您的订单" + order.getOrderNo() + "已制作完成，请前往" + windowName + "取餐（取餐号：" + order.getPickupNo() + "）", "order_status");

        // WebSocket 实时推送
        pushToUser(order, 2, "制作完成待取餐", "您的订单已完成，请前往" + windowName + "取餐");

        // 发送 RabbitMQ 延迟消息：24小时后自动确认取餐
        if (orderDelaySender != null) {
            orderDelaySender.sendPickupTimeoutMessage(orderId);
        }
    }

    // ==================== WebSocket 推送辅助方法 ====================

    private void saveNotification(Long userId, Long orderId, String title, String content, String type) {
        TNotification n = new TNotification();
        n.setUserId(userId);
        n.setOrderId(orderId);
        n.setTitle(title);
        n.setContent(content);
        n.setType(type);
        n.setIsRead(0);
        n.setCreateTime(new Date());
        tNotificationService.save(n);
    }

    /** 推送给订单相关的管理员（窗口管理员 + 食堂管理员） */
    private void pushToAdmin(TOrder order, String type, String title, String message) {
        try {
            WsMessageVO msg = WsMessageVO.builder()
                .type(type)
                .data(WsMessageVO.OrderPayload.builder()
                    .orderId(order.getId())
                    .orderNo(order.getOrderNo())
                    .pickupNo(order.getPickupNo())
                    .status(order.getStatus())
                    .statusText(title)
                    .message(message)
                    .build())
                .timestamp(System.currentTimeMillis())
                .build();
            String json = new ObjectMapper().writeValueAsString(msg);

            boolean pushed = false;
            TWindow win = tWindowMapper.selectById(order.getWindowId());
            if (win != null && win.getAdminId() != null) {
                wsSessionManager.sendToUser(win.getAdminId(), json);
                pushed = true;
            }
            if (win != null) {
                TCanteen canteen = tCanteenMapper.selectById(win.getCanteenId());
                if (canteen != null && canteen.getAdminId() != null && !canteen.getAdminId().equals(win.getAdminId())) {
                    wsSessionManager.sendToUser(canteen.getAdminId(), json);
                    pushed = true;
                }
            }
            if (pushed) {
                log.info("[WS] 推送管理员: type={}, orderNo={}, message={}", type, order.getOrderNo(), message);
            }
        } catch (Exception e) {
            log.error("WebSocket 推送管理员失败: orderId=" + order.getId(), e);
        }
    }

    private void pushToUser(TOrder order, int status, String statusText, String message) {
        try {
            WsMessageVO msg = WsMessageVO.builder()
                .type("ORDER_STATUS_UPDATE")
                .data(WsMessageVO.OrderPayload.builder()
                    .orderId(order.getId())
                    .orderNo(order.getOrderNo())
                    .pickupNo(order.getPickupNo())
                    .status(status)
                    .statusText(statusText)
                    .message(message)
                    .build())
                .timestamp(System.currentTimeMillis())
                .build();
            String json = new ObjectMapper().writeValueAsString(msg);
            wsSessionManager.sendToUser(order.getUserId(), json);
            log.info("[WS] 推送用户: orderNo={}, status={}, message={}, userId={}", order.getOrderNo(), statusText, message, order.getUserId());
        } catch (Exception e) {
            log.error("WebSocket 推送失败: orderId=" + order.getId(), e);
        }
    }

    @Override
    @Transactional
    public void pickupOrder(Long orderId, String pickupNo) {
        TOrder order = tOrderMapper.selectById(orderId);
        if (order == null) {
            throw new RuntimeException("订单不存在");
        }
        if (order.getStatus() != 2) {
            throw new RuntimeException("订单状态不允许取餐，当前状态：" + getStatusText(order.getStatus()));
        }
        // 验证取餐号（如果提供）
        if (pickupNo != null && !pickupNo.isEmpty() && !order.getPickupNo().equals(pickupNo)) {
            throw new RuntimeException("取餐号验证失败");
        }
        order.setStatus(3);
        order.setPickupTime(new Date());
        tOrderMapper.updateById(order);

        // 通知管理员
        TUser pickupUser = tUserMapper.selectById(order.getUserId());
        String pickupStudentName = pickupUser != null ? pickupUser.getUsername() : "学生";
        pushToAdmin(order, "ORDER_PICKED_UP", "订单已取餐",
            pickupStudentName + " 已取餐 " + order.getOrderNo() + "（取餐号：" + order.getPickupNo() + "）");
    }

    @Override
    @Transactional
    public void confirmPickupByUser(Long orderId, Long userId, String pickupNo) {
        // 归属校验：学生只能确认本人订单，防止越权操作他人订单
        validateOrderOwnership(orderId, userId);
        // 状态与取餐号校验复用管理员确认取餐逻辑
        pickupOrder(orderId, pickupNo);
    }

    @Override
    public Page<OrderListVO> listByCanteen(Long canteenId, Integer status, String timeSlot,
                                            Boolean accepted, int page, int size) {
        // 先查该食堂的所有窗口
        LambdaQueryWrapper<TWindow> winWrapper = new LambdaQueryWrapper<>();
        winWrapper.eq(TWindow::getCanteenId, canteenId);
        List<TWindow> windows = tWindowMapper.selectList(winWrapper);
        List<Long> windowIds = windows.stream().map(TWindow::getId).collect(Collectors.toList());
        if (windowIds.isEmpty()) {
            Page<OrderListVO> empty = new Page<>(page, size);
            empty.setRecords(new ArrayList<>());
            return empty;
        }
        LambdaQueryWrapper<TOrder> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(TOrder::getWindowId, windowIds);
        if (status != null) wrapper.eq(TOrder::getStatus, status);
        if (status != null && status == 1 && accepted != null) {
            if (accepted) {
                wrapper.isNotNull(TOrder::getAcceptTime);
            } else {
                wrapper.isNull(TOrder::getAcceptTime);
            }
        }
        if (timeSlot != null && !timeSlot.isEmpty()) wrapper.eq(TOrder::getPickupTimeSlot, timeSlot);
        wrapper.orderByDesc(TOrder::getCreateTime);
        return queryOrderList(tOrderMapper.selectPage(new Page<>(page, size), wrapper));
    }

    @Override
    public void remindPickup(Long orderId) {
        TOrder order = tOrderMapper.selectById(orderId);
        if (order == null) throw new RuntimeException("订单不存在");
        pushToUser(order, 2, "取餐提醒", "您的订单" + order.getOrderNo() + "已制作完成，请尽快前往窗口取餐（取餐号：" + order.getPickupNo() + "）");
    }

    @Override
    public Long getPendingCount(Long userId) {
        LambdaQueryWrapper<TOrder> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TOrder::getUserId, userId);
        wrapper.eq(TOrder::getStatus, 2); // 制作完成待取餐
        return tOrderMapper.selectCount(wrapper);
    }

    @Override
    public Map<String, Long> getOrderCountsByStatus(Long canteenId, Long windowId) {
        LambdaQueryWrapper<TOrder> wrapper = new LambdaQueryWrapper<>();
        if (canteenId != null) {
            // 查该食堂所有窗口ID
            LambdaQueryWrapper<TWindow> winWrapper = new LambdaQueryWrapper<>();
            winWrapper.eq(TWindow::getCanteenId, canteenId);
            List<TWindow> windows = tWindowMapper.selectList(winWrapper);
            List<Long> windowIds = windows.stream().map(TWindow::getId).collect(Collectors.toList());
            if (windowIds.isEmpty()) {
                Map<String, Long> empty = new HashMap<>();
                empty.put("pending", 0L); empty.put("preparing", 0L);
                empty.put("ready", 0L); empty.put("done", 0L);
                empty.put("cancelled", 0L); empty.put("total", 0L);
                return empty;
            }
            wrapper.in(TOrder::getWindowId, windowIds);
        } else if (windowId != null) {
            wrapper.eq(TOrder::getWindowId, windowId);
        }

        List<TOrder> all = tOrderMapper.selectList(wrapper);

        Map<String, Long> counts = new HashMap<>();
        counts.put("pending", all.stream().filter(o -> o.getStatus() != null && o.getStatus() == 1 && o.getAcceptTime() == null).count());
        counts.put("preparing", all.stream().filter(o -> o.getStatus() != null && o.getStatus() == 1 && o.getAcceptTime() != null).count());
        counts.put("ready", all.stream().filter(o -> o.getStatus() != null && o.getStatus() == 2).count());
        counts.put("done", all.stream().filter(o -> o.getStatus() != null && o.getStatus() == 3).count());
        counts.put("cancelled", all.stream().filter(o -> o.getStatus() != null && o.getStatus() == 4).count());
        counts.put("total", (long) all.size());
        return counts;
    }

    // ==================== 私有辅助方法 ====================

    /**
     * 分页查询结果转 OrderListVO
     */
    private Page<OrderListVO> queryOrderList(Page<TOrder> pageResult) {
        List<TOrder> orders = pageResult.getRecords();

        // 批量查用户和窗口名
        Set<Long> userIds = orders.stream().map(TOrder::getUserId).collect(Collectors.toSet());
        Set<Long> windowIds = orders.stream().map(TOrder::getWindowId).collect(Collectors.toSet());

        Map<Long, String> userNameMap = new HashMap<>();
        if (!userIds.isEmpty()) {
            List<TUser> users = tUserMapper.selectBatchIds(userIds);
            for (TUser u : users) {
                userNameMap.put(u.getId(), u.getUsername());
            }
        }

        Map<Long, String> windowNameMap = new HashMap<>();
        if (!windowIds.isEmpty()) {
            List<TWindow> windows = tWindowMapper.selectBatchIds(windowIds);
            for (TWindow w : windows) {
                windowNameMap.put(w.getId(), w.getName());
            }
        }

        List<OrderListVO> records = orders.stream().map(o -> {
            OrderListVO vo = new OrderListVO();
            vo.setOrderId(o.getId());
            vo.setOrderNo(o.getOrderNo());
            vo.setPickupNo(o.getPickupNo());
            vo.setSeckillActivityId(o.getSeckillActivityId());
            vo.setStudentName(userNameMap.getOrDefault(o.getUserId(), "未知"));
            vo.setWindowName(windowNameMap.getOrDefault(o.getWindowId(), "未知窗口"));
            vo.setTotalAmount(o.getTotalAmount());
            vo.setStatus(o.getStatus());
            vo.setStatusText(getStatusText(o.getStatus()));
            vo.setPickupTimeSlot(o.getPickupTimeSlot());
            vo.setCreateTime(o.getCreateTime());
            vo.setAcceptTime(o.getAcceptTime());
            vo.setPayExpireTime(o.getPayExpireTime());
            return vo;
        }).collect(Collectors.toList());

        Page<OrderListVO> resultPage = new Page<>(pageResult.getCurrent(), pageResult.getSize());
        resultPage.setRecords(records);
        resultPage.setTotal(pageResult.getTotal());
        return resultPage;
    }

    /**
     * 生成订单编号：yyyyMMdd + 4位自增序号
     * <p>
     * 序号走 Redis INCR 原子发号。原先取「当天订单 count + 1」，500 并发下各线程查到的
     * count 一样 → 生成同一个订单号 → 撞 order_no 唯一索引 → 整单回滚（压测 500 个下单只落库 6 单）。
     */
    private String generateOrderNo() {
        String today = new SimpleDateFormat("yyyyMMdd").format(new Date());
        long seq = nextSeq("order:no:seq:" + today, () -> {
            LambdaQueryWrapper<TOrder> wrapper = new LambdaQueryWrapper<>();
            wrapper.apply("DATE(create_time) = CURDATE()");
            return tOrderMapper.selectCount(wrapper);
        });
        return today + String.format("%04d", seq);
    }

    /**
     * 生成取餐号：按窗口当日自增 A001, B001...
     * <p>
     * 序号同样走 Redis INCR——原先按窗口 count + 1 生成，并发下会给两个订单发同一个取餐号。
     */
    private String generatePickupNo(Long windowId) {
        String today = new SimpleDateFormat("yyyyMMdd").format(new Date());
        long seq = nextSeq("pickup:no:seq:" + today + ":" + windowId, () -> {
            LambdaQueryWrapper<TOrder> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(TOrder::getWindowId, windowId);
            wrapper.apply("DATE(create_time) = CURDATE()");
            return tOrderMapper.selectCount(wrapper);
        });
        char prefix = (char) ('A' + (windowId - 1) % 26);
        return prefix + String.format("%03d", seq);
    }

    /**
     * 取当日自增序号：Redis INCR 原子递增，并发下每条都是唯一值。
     * <p>
     * key 当天首次出现时用 baseSupplier（DB 里当天已有的订单数）做种，SETNX 保证只有一个线程
     * 能写成功——这样 Redis 重启丢 key 后从 DB 现有数量往后接着发，不会退回已用过的号段。
     */
    private long nextSeq(String key, Supplier<Long> baseSupplier) {
        if (!Boolean.TRUE.equals(stringRedisTemplate.hasKey(key))) {
            stringRedisTemplate.opsForValue().setIfAbsent(key, String.valueOf(baseSupplier.get()), 2, TimeUnit.DAYS);
        }
        Long seq = stringRedisTemplate.opsForValue().increment(key);
        if (seq == null) {
            throw new RuntimeException("订单号发号失败：Redis 未返回序号");
        }
        return seq;
    }

    /**
     * 验证订单归属
     * <p>
     * 对外暴露的原因：{@code PaymentController} 发起支付、主动查询状态之前必须过这一关，
     * 否则任何登录用户拿别人的订单号就能拉起支付、查到别人的订单状态。
     */
    @Override
    public TOrder validateOrderOwnership(Long orderId, Long userId) {
        TOrder order = tOrderMapper.selectById(orderId);
        if (order == null) {
            throw new RuntimeException("订单不存在");
        }
        if (!order.getUserId().equals(userId)) {
            throw new RuntimeException("无权操作该订单");
        }
        return order;
    }

    /**
     * 取消订单时恢复库存
     * <p>
     * ⚠️ 必须走原子 SQL（tDishMapper.restoreStock），不能"查出来 +1 再整行写回"。
     * <p>
     * 原先的写法（selectById → setStock(stock+qty) → updateById）在并发取消同一菜品时会<b>丢更新</b>：
     * cancelOrder 上有 @Transactional，而 MySQL REPEATABLE READ 的 ReadView 在<b>事务第一次快照读</b>时
     * 就固定了（cancelOrder 的第一行 validateOrderOwnership 就是），之后还要经过两次支付宝 HTTP
     * （queryTrade + closeTrade，约 0.8s）才走到这里；所以这里 selectById 读到的往往是
     * <b>事务开始那一刻的库存快照</b>，而 updateById 写的是 Java 里算好的<b>字面量</b>（盲写），
     * 两个并发事务各自写回"自己快照 +1"，后写的那个把先提交的直接覆盖掉 ⇒ 100% 丢一次 +1。
     * 丢更新的窗口是<b>整个事务时长</b>，不是 select 与 update 之间的那几毫秒。
     * <p>
     * 对照组就是隔壁扣库存的 reduceStock —— 那条早就是 SQL 原子条件更新，一好一坏刚好互为参照。
     * 2026-07-30 对照实验：5 轮、每轮 2 笔并发取消同一菜品，5/5 轮只涨 +1（修复前），修复后 5/5 涨 +2。
     */
    private void restoreStock(Long orderId) {
        LambdaQueryWrapper<TOrderDetail> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TOrderDetail::getOrderId, orderId);
        List<TOrderDetail> details = tOrderDetailMapper.selectList(wrapper);
        for (TOrderDetail detail : details) {
            tDishMapper.restoreStock(detail.getDishId(), detail.getQuantity());
        }
    }

    /**
     * 构建订单状态时间线
     */
    private List<OrderDetailVO.TimelineEntry> buildTimeline(TOrder order) {
        List<OrderDetailVO.TimelineEntry> timeline = new ArrayList<>();
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");

        // 下单
        addTimelineEntry(timeline, order.getCreateTime(), "下单", 0, sdf);
        // 支付
        if (order.getPayTime() != null) {
            addTimelineEntry(timeline, order.getPayTime(), "支付成功", 1, sdf);
        }
        // 开始制作（接单）
        if (order.getAcceptTime() != null) {
            addTimelineEntry(timeline, order.getAcceptTime(), "开始制作", 1, sdf);
        }
        // 制作完成
        if (order.getFinishTime() != null) {
            addTimelineEntry(timeline, order.getFinishTime(), "制作完成", 2, sdf);
        }
        // 已取餐
        if (order.getPickupTime() != null) {
            addTimelineEntry(timeline, order.getPickupTime(), "已取餐", 3, sdf);
        }
        // 已取消
        if (order.getCancelTime() != null) {
            addTimelineEntry(timeline, order.getCancelTime(), "已取消", 4, sdf);
        }

        return timeline;
    }

    private void addTimelineEntry(List<OrderDetailVO.TimelineEntry> timeline, Date time,
                                   String action, Integer status, SimpleDateFormat sdf) {
        OrderDetailVO.TimelineEntry entry = new OrderDetailVO.TimelineEntry();
        entry.setTime(sdf.format(time));
        entry.setAction(action);
        entry.setStatus(status);
        timeline.add(entry);
    }

    /**
     * 获取状态文本
     */
    private String getStatusText(Integer status) {
        switch (status) {
            case 0: return "待支付";
            case 1: return "已支付待制作";
            case 2: return "制作完成待取餐";
            case 3: return "已取餐";
            case 4: return "已取消";
            default: return "未知";
        }
    }

}




