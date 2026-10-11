package com.dyc.ooc.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.dyc.ooc.domain.vo.OrderDetailVO;
import com.dyc.ooc.domain.vo.OrderListVO;
import com.dyc.ooc.domain.vo.OrderSubmitVO;
import com.dyc.ooc.domain.vo.WsMessageVO;
import com.dyc.ooc.domain.pojo.*;
import com.dyc.ooc.mapper.*;
import com.dyc.ooc.mq.OrderDelaySender;
import com.dyc.ooc.service.TNotificationService;
import com.dyc.ooc.service.TOrderService;
import com.dyc.ooc.service.TSeckillActivityService;
import com.dyc.ooc.websocket.WebSocketSessionManager;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.*;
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
     * 创建单个订单（内部复用方法，普通下单与秒杀下单共用）
     * @param clearCart 是否单独清空购物车（batchSubmit统一清空，submitOrder各自清空）
     * @param seckillActivityId 秒杀活动ID（普通订单传 null）
     * @param seckillPrice 秒杀价（非 null 时覆盖菜品原价，普通订单传 null）
     */
    private OrderSubmitVO createOrder(Long userId, Long windowId, List<Map<String, Object>> items,
                                       String pickupTimeSlot, String remark, String paymentMethod,
                                       boolean clearCart, Long seckillActivityId, BigDecimal seckillPrice) {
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
        order.setPaymentMethod(paymentMethod);
        order.setRemark(remark);
        Date now = new Date();
        order.setCreateTime(now);
        order.setPayExpireTime(new Date(now.getTime() + 24 * 60 * 60 * 1000L));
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
    @Transactional
    public void payOrder(Long orderId, Long userId, String paymentMethod) {
        TOrder order = validateOrderOwnership(orderId, userId);
        if (order.getStatus() != 0) {
            throw new RuntimeException("订单状态不允许支付，当前状态：" + getStatusText(order.getStatus()));
        }
        if (order.getPayExpireTime() != null && order.getPayExpireTime().before(new Date())) {
            throw new RuntimeException("支付已过期，请重新下单");
        }
        order.setStatus(1);
        order.setPaymentMethod(paymentMethod);
        order.setPayTime(new Date());
        tOrderMapper.updateById(order);

        // 支付成功后通知管理员
        TWindow win = tWindowMapper.selectById(order.getWindowId());
        String winName = win != null ? win.getName() : "窗口";
        TUser payer = tUserMapper.selectById(userId);
        String payerName = payer != null ? payer.getUsername() : "学生";
        pushToAdmin(order, "NEW_ORDER", "新订单",
            "收到新订单：" + payerName + " 在" + winName + "下单 ¥" + order.getTotalAmount() + "，取餐号 " + order.getPickupNo());
    }

    @Override
    @Transactional
    public void cancelOrder(Long orderId, Long userId, String reason) {
        TOrder order = validateOrderOwnership(orderId, userId);
        if (order.getStatus() == 3 || order.getStatus() == 4) {
            throw new RuntimeException("订单状态不允许取消，当前状态：" + getStatusText(order.getStatus()));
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
     */
    private String generateOrderNo() {
        String today = new SimpleDateFormat("yyyyMMdd").format(new Date());
        LambdaQueryWrapper<TOrder> wrapper = new LambdaQueryWrapper<>();
        wrapper.apply("DATE(create_time) = CURDATE()");
        long count = tOrderMapper.selectCount(wrapper);
        return today + String.format("%04d", count + 1);
    }

    /**
     * 生成取餐号：按窗口当日自增 A001, B001...
     */
    private String generatePickupNo(Long windowId) {
        LambdaQueryWrapper<TOrder> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TOrder::getWindowId, windowId);
        wrapper.apply("DATE(create_time) = CURDATE()");
        long count = tOrderMapper.selectCount(wrapper);
        char prefix = (char) ('A' + (windowId - 1) % 26);
        return prefix + String.format("%03d", count + 1);
    }

    /**
     * 验证订单归属
     */
    private TOrder validateOrderOwnership(Long orderId, Long userId) {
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
     */
    private void restoreStock(Long orderId) {
        LambdaQueryWrapper<TOrderDetail> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TOrderDetail::getOrderId, orderId);
        List<TOrderDetail> details = tOrderDetailMapper.selectList(wrapper);
        for (TOrderDetail detail : details) {
            TDish dish = tDishMapper.selectById(detail.getDishId());
            if (dish != null) {
                dish.setStock(dish.getStock() + detail.getQuantity());
                dish.setSales(dish.getSales() - detail.getQuantity());
                tDishMapper.updateById(dish);
            }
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




