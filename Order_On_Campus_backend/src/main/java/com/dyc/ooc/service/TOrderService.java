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
     * 支付订单
     * @param orderId 订单ID
     * @param userId 用户ID
     * @param paymentMethod 支付方式
     */
    void payOrder(Long orderId, Long userId, String paymentMethod);

    /**
     * 取消订单
     * @param orderId 订单ID
     * @param userId 用户ID
     * @param reason 取消原因
     */
    void cancelOrder(Long orderId, Long userId, String reason);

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
