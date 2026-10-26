package com.dyc.ooc.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dyc.ooc.domain.pojo.TOrder;
import com.baomidou.mybatisplus.extension.service.IService;
import com.dyc.ooc.domain.vo.OrderDetailVO;
import com.dyc.ooc.domain.vo.OrderListVO;
import com.dyc.ooc.domain.vo.OrderSubmitVO;

import java.util.List;
import java.util.Map;

/**
* @author dyc
* @description 针对表【t_order(订单表)】的数据库操作Service
* @createDate 2026-06-15 18:44:50
*/
public interface TOrderService extends IService<TOrder> {

    /**
     * 批量提交订单（多窗口 — 自动按菜品窗口分组拆单）
     */
    List<OrderSubmitVO> batchSubmit(Long userId, List<Map<String, Object>> items,
                                      String pickupTimeSlot, String remark, String paymentMethod);

    /**
     * 提交订单
     * @param userId 用户ID
     * @param windowId 窗口ID
     * @param items 菜品列表 [{dishId, quantity}]
     * @param pickupTimeSlot 取餐时段
     * @param remark 备注
     * @param paymentMethod 支付方式
     * @return 订单提交结果VO
     */
    OrderSubmitVO submitOrder(Long userId, Long windowId, List<Map<String, Object>> items,
                               String pickupTimeSlot, String remark, String paymentMethod);

    /**
     * 创建秒杀订单（MQ 消费者异步调用）
     * <p>
     * 复用普通下单链路（扣菜品库存、生成订单号/取餐号、发超时消息），
     * 区别：单价用活动秒杀价覆盖、数量固定 1、订单标记 seckillActivityId。
     * 菜品库存不足或一人一单唯一索引撞 → 抛异常（调用方负责回补 Redis）。
     *
     * @param activityId 秒杀活动ID
     * @param userId 用户ID
     * @param pickupTimeSlot 取餐时段
     * @param remark 备注
     * @param paymentMethod 支付方式
     * @return 订单提交结果VO
     */
    OrderSubmitVO createSeckillOrder(Long activityId, Long userId, String pickupTimeSlot,
                                     String remark, String paymentMethod);

    /**
     * 获取订单列表（学生端）
     * @param userId 用户ID
     * @param status 订单状态（可选）
     * @param page 页码
     * @param size 每页条数
     * @return 分页结果
     */
    Page<OrderListVO> listByStudent(Long userId, Integer status, int page, int size);

    /**
     * 获取订单列表（食堂管理员端）
     * @param windowId 窗口ID
     * @param status 订单状态（可选）
     * @param timeSlot 取餐时间段（可选）
     * @param page 页码
     * @param size 每页条数
     * @return 分页结果
     */
    Page<OrderListVO> listByAdmin(Long windowId, Integer status, String timeSlot, Boolean accepted, int page, int size);

    /**
     * 获取订单详情
     * @param orderId 订单ID
     * @return 订单详情VO
     */
    OrderDetailVO getOrderDetail(Long orderId);

    /**
     * 支付宝支付成功后落库 —— 异步通知与主动查询两条路径的<b>唯一共用入口</b>
     * <p>
     * 两个入口各写一遍落库逻辑迟早会漂移（改了一处忘了另一处），所以金额校验、幂等、改状态、
     * 推管理员通知这四件事全部收在这里。
     * <p>
     * <b>幂等靠数据库条件更新（{@code WHERE id=? AND status=0}）保证，不是"先查后改"</b>：
     * 异步通知和主动查询会并发到达，先查后改在并发下必然重复处理。
     * <p>
     * <b>实现上开了独立事务（{@code REQUIRES_NEW}）</b>：取消订单、MQ 超时消费者都会在
     * 自己的事务里调它，若用默认的 REQUIRED，本方法抛异常会把外层事务标记成 rollback-only，
     * 外层即使 try-catch 吞掉异常，提交时仍会抛 {@code UnexpectedRollbackException}。
     * 见实现类方法上的详细说明。
     *
     * @param orderId       订单ID
     * @param alipayTradeNo 支付宝交易号（{@code trade_no}），落到 {@code t_order.alipay_trade_no}
     * @param totalAmount   支付宝侧实付金额（字符串原样传入，内部转 BigDecimal 后 compareTo 比对）
     * @return true = 本次调用真的把订单从「待支付」改成了「已支付」；
     *         false = 订单已支付/已取消，本次什么都没做（重复通知的幂等命中）
     * @throws RuntimeException 订单不存在 / 金额格式非法 / 实付金额与订单金额不一致
     */
    boolean markPaidByAlipay(Long orderId, String alipayTradeNo, String totalAmount);

    /**
     * 按订单号查订单
     * <p>
     * 支付宝回调只带 {@code out_trade_no}（本项目即 {@code order_no}），拿不到自增主键，
     * 所以回调路径需要这个入口。{@code order_no} 有唯一索引，返回值最多一条。
     *
     * @param orderNo 订单编号
     * @return 订单；不存在返回 null
     */
    TOrder getByOrderNo(String orderNo);

    /**
     * 校验订单归属（订单存在 + 属于该用户）
     * <p>
     * 发起支付、主动查询等接口必须先过这一关，否则任何登录用户都能拿别人的订单号去拉起支付/查状态。
     *
     * @param orderId 订单ID
     * @param userId  用户ID
     * @return 订单实体
     * @throws RuntimeException 订单不存在 / 该订单不属于此用户
     */
    TOrder validateOrderOwnership(Long orderId, Long userId);

    /**
     * 取消订单
     * <p>
     * 动手之前会先向支付宝确认这笔订单<b>是不是已经付过款了</b>：
     * 用户可能在收银台付完钱但没跳回来（异步通知本机收不到、主动查询也没被触发），
     * 本地看到的状态仍是「待支付」。这种情况下必须<b>拒绝取消并改为落库</b>，
     * 否则就是"钱收了、单没了"——这是"不丢单"原则的底线。
     * <p>
     * 返回值设计成 boolean 而不是依赖抛异常，是因为"订单其实已支付"属于**正常业务分支**，
     * 不是错误；而且落库动作必须随事务一起提交，抛异常会把刚落库的支付记录一并回滚掉。
     *
     * @param orderId 订单ID
     * @param userId  用户ID
     * @param reason  取消原因
     * @return true = 订单已取消；false = 订单实际已完成支付，**未取消**（已在方法内补齐落库）
     * @throws RuntimeException 订单不存在 / 不属于该用户 / 状态不允许取消
     */
    boolean cancelOrder(Long orderId, Long userId, String reason);

    /**
     * 开始制作（食堂管理员）
     * @param orderId 订单ID
     */
    void startPrepare(Long orderId);

    /**
     * 制作完成（食堂管理员）
     * @param orderId 订单ID
     */
    void finishOrder(Long orderId);

    /**
     * 确认取餐（食堂管理员）
     * @param orderId 订单ID
     * @param pickupNo 取餐号（可选验证）
     */
    void pickupOrder(Long orderId, String pickupNo);

    /**
     * 学生确认取餐（仅限本人订单）
     * @param orderId 订单ID
     * @param userId 当前登录用户ID（必须为订单归属人）
     * @param pickupNo 取餐号（可选验证）
     */
    void confirmPickupByUser(Long orderId, Long userId, String pickupNo);

    /**
     * 获取订单列表（食堂管理员端 — 查整个食堂的所有窗口）
     */
    Page<OrderListVO> listByCanteen(Long canteenId, Integer status, String timeSlot, Boolean accepted, int page, int size);

    /**
     * 获取当前用户待取餐订单数量
     * @param userId 用户ID
     * @return 待取餐数量
     */
    Long getPendingCount(Long userId);

    void remindPickup(Long orderId);

    /**
     * 订单状态统计（不分页，独立于列表接口）
     * @param canteenId 食堂ID（可选）
     * @param windowId 窗口ID（可选）
     * @return 各状态订单数量 {pending, ready, done, cancelled, total}
     */
    Map<String, Long> getOrderCountsByStatus(Long canteenId, Long windowId);

}
