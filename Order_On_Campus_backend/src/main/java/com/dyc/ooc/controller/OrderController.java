package com.dyc.ooc.controller;

import cn.dev33.satoken.annotation.SaCheckRole;
import cn.dev33.satoken.annotation.SaMode;
import cn.dev33.satoken.stp.StpUtil;
import cn.dev33.satoken.util.SaResult;
import com.dyc.ooc.domain.pojo.TOrder;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dyc.ooc.domain.vo.OrderDetailVO;
import com.dyc.ooc.domain.vo.OrderListVO;
import com.dyc.ooc.domain.vo.OrderSubmitVO;
import com.dyc.ooc.service.TOrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@Slf4j
@RequestMapping("/api/v1/orders")
@Tag(name = "订单管理", description = "提交订单、取消、状态流转等相关接口（支付相关接口见 PaymentController）")
public class OrderController {

    @Autowired
    private TOrderService tOrderService;

    /**
     * 7.1 提交订单
     */
    @PostMapping
    @Operation(summary = "提交订单", description = "创建新订单，扣减库存，生成取餐号，清空购物车")
    public SaResult submit(@RequestBody Map<String, Object> body) {
        Long userId = StpUtil.getLoginIdAsLong();
        Long windowId = body.get("windowId") != null ? Long.valueOf(body.get("windowId").toString()) : null;
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) body.get("items");
        String pickupTimeSlot = (String) body.get("pickupTimeSlot");
        String remark = (String) body.get("remark");
        String paymentMethod = (String) body.get("paymentMethod");

        if (items == null || items.isEmpty()) {
            return SaResult.error("菜品列表不能为空");
        }

        try {
            if (windowId != null) {
                // 单个窗口下单（兼容旧模式）
                OrderSubmitVO result = tOrderService.submitOrder(userId, windowId, items,
                        pickupTimeSlot, remark, paymentMethod);
                log.info("用户{}提交订单，订单号={}", userId, result.getOrderNo());
                return SaResult.data(result).setCode(201);
            } else {
                // 无windowId → 批量下单（自动按菜品窗口分组拆单）
                List<OrderSubmitVO> results = tOrderService.batchSubmit(userId, items,
                        pickupTimeSlot, remark, paymentMethod);
                log.info("用户{}批量提交{}个订单", userId, results.size());
                return SaResult.data(results).setCode(201);
            }
        } catch (RuntimeException e) {
            log.warn("提交订单失败: {}", e.getMessage());
            return SaResult.error(e.getMessage());
        }
    }

    /**
     * 7.2 获取订单列表
     * - 学生端：不传 windowId，按 userId 查询
     * - 管理员端：传 windowId，按窗口查询
     */
    @GetMapping
    @Operation(summary = "获取订单列表", description = "学生端/管理员端通用，传windowId则为管理员视图")
    public SaResult list(@RequestParam(required = false) Long windowId,
                         @RequestParam(required = false) Long canteenId,
                         @RequestParam(required = false) Integer status,
                         @RequestParam(required = false) String timeSlot,
                         @RequestParam(required = false) Boolean accepted,
                         @RequestParam(defaultValue = "1") int page,
                         @RequestParam(defaultValue = "10") int size) {
        Long userId = StpUtil.getLoginIdAsLong();
        Page<OrderListVO> result;
        if (canteenId != null) {
            // 食堂管理员 — 查该食堂所有窗口的订单
            result = tOrderService.listByCanteen(canteenId, status, timeSlot, accepted, page, size);
        } else if (windowId != null) {
            result = tOrderService.listByAdmin(windowId, status, timeSlot, accepted, page, size);
        } else {
            result = tOrderService.listByStudent(userId, status, page, size);
        }
        return SaResult.data(result);
    }

    /**
     * 7.3 获取订单详情
     */
    @GetMapping("/{id}")
    @Operation(summary = "获取订单详情", description = "查看订单完整信息：学生信息、窗口信息、菜品明细、状态时间线")
    public SaResult detail(@PathVariable Long id) {
        try {
            // 权限校验：先查订单归属
            TOrder order = tOrderService.getById(id);
            if (order == null) {
                return SaResult.error("订单不存在");
            }
            long loginId = StpUtil.getLoginIdAsLong();
            String role = StpUtil.getRoleList().stream().findFirst().orElse("student");
            // 学生只能看自己的订单
            if ("student".equals(role) && !order.getUserId().equals(loginId)) {
                return SaResult.error("无权查看该订单").setCode(403);
            }
            // 管理员可查看对应窗口订单（由业务逻辑自行控制），system_admin 可查看全部
            OrderDetailVO result = tOrderService.getOrderDetail(id);
            return SaResult.data(result);
        } catch (RuntimeException e) {
            return SaResult.error(e.getMessage());
        }
    }

    /**
     * 7.4 支付订单 —— 已删除
     * <p>
     * 原接口 {@code POST /orders/{id}/pay} 是「调用方说付了就付了」：只要登录、只要订单是自己的，
     * 就能零成本把订单刷成已支付，没有任何外部支付网关参与，属于可绕过支付的越权刷单漏洞。
     * <p>
     * 接入支付宝沙箱后，订单状态必须由真实支付结果驱动，故<b>直接删除而不是"保留 + 加鉴权"</b>——
     * 留一个能改订单状态的接口，无论怎么鉴权都是多余攻击面。
     * 支付相关接口全部迁到 {@link PaymentController}（前缀 {@code /api/v1/pay}）。
     */

    /**
     * 7.5 取消订单
     * <p>
     * 返回值是 boolean 而不是 void：方法内部动手前会先向支付宝确认这单是不是已经付过款了
     * （用户付完没跳回来时，本地看还是「待支付」）。若发现其实已付款，就<b>不取消</b>、
     * 改为补齐落库并返回 false —— 这时不能对用户说"订单已取消"。
     */
    @PostMapping("/{id}/cancel")
    @Operation(summary = "取消订单", description = "取消订单并恢复菜品库存；若发现订单实际已支付则转为落库并拒绝取消")
    public SaResult cancel(@PathVariable Long id, @RequestBody Map<String, String> body) {
        Long userId = StpUtil.getLoginIdAsLong();
        String reason = body.getOrDefault("reason", "无");
        try {
            if (!tOrderService.cancelOrder(id, userId, reason)) {
                // 取消之前查到支付宝侧已支付成功，订单已按已支付落库，并没有真的取消。
                // 用 409 Conflict 而不是 200：请求本身没问题，是订单当前状态不允许这个操作。
                log.warn("用户{}尝试取消订单{}，但该订单已支付，已转为落库", userId, id);
                return SaResult.error("该订单已支付成功，无法取消").setCode(409);
            }
            log.info("用户{}取消订单{}，原因：{}", userId, id, reason);
            return SaResult.ok("订单已取消");
        } catch (RuntimeException e) {
            return SaResult.error(e.getMessage());
        }
    }

    /**
     * 7.6 开始制作（食堂管理员）
     */
    @PostMapping("/{id}/start-prepare")
    @Operation(summary = "开始制作", description = "食堂管理员接单，开始制作菜品")
    @SaCheckRole(value = {"canteen_admin", "system_admin"}, mode = SaMode.OR)
    public SaResult startPrepare(@PathVariable Long id) {
        try {
            tOrderService.startPrepare(id);
            log.info("订单{}开始制作", id);
            return SaResult.ok("已接单，开始制作");
        } catch (RuntimeException e) {
            return SaResult.error(e.getMessage());
        }
    }

    /**
     * 7.7 制作完成（食堂管理员）
     */
    @PostMapping("/{id}/finish")
    @Operation(summary = "制作完成", description = "菜品制作完成，通知学生取餐")
    @SaCheckRole(value = {"canteen_admin", "system_admin"}, mode = SaMode.OR)
    public SaResult finish(@PathVariable Long id) {
        try {
            tOrderService.finishOrder(id);
            log.info("订单{}制作完成", id);
            return SaResult.ok("制作完成，已通知取餐");
        } catch (RuntimeException e) {
            return SaResult.error(e.getMessage());
        }
    }

    /**
     * 7.8 确认取餐（食堂管理员）
     */
    @PostMapping("/{id}/pickup")
    @Operation(summary = "确认取餐", description = "确认学生已取餐，支持取餐号验证")
    @SaCheckRole(value = {"canteen_admin", "system_admin"}, mode = SaMode.OR)
    public SaResult pickup(@PathVariable Long id, @RequestBody(required = false) Map<String, String> body) {
        String pickupNo = body != null ? body.get("pickupNo") : null;
        try {
            tOrderService.pickupOrder(id, pickupNo);
            log.info("订单{}确认取餐", id);
            return SaResult.ok("取餐确认成功");
        } catch (RuntimeException e) {
            return SaResult.error(e.getMessage());
        }
    }

    /**
     * 7.8b 学生确认取餐（仅限本人订单）
     */
    @PostMapping("/{id}/confirm-pickup")
    @Operation(summary = "学生确认取餐", description = "学生确认已取到本人订单的餐品，取餐号可选验证")
    public SaResult confirmPickup(@PathVariable Long id, @RequestBody(required = false) Map<String, String> body) {
        Long userId = StpUtil.getLoginIdAsLong();
        String pickupNo = body != null ? body.get("pickupNo") : null;
        try {
            tOrderService.confirmPickupByUser(id, userId, pickupNo);
            log.info("学生{}确认订单{}取餐", userId, id);
            return SaResult.ok("取餐确认成功");
        } catch (RuntimeException e) {
            return SaResult.error(e.getMessage());
        }
    }

    /**
     * 提醒用户取餐（管理员向学生发送 WebSocket 提醒）
     */
    @PostMapping("/{id}/remind")
    @Operation(summary = "提醒取餐", description = "食堂管理员向学生发送取餐提醒")
    @SaCheckRole(value = {"canteen_admin", "system_admin"}, mode = SaMode.OR)
    public SaResult remindPickup(@PathVariable Long id) {
        tOrderService.remindPickup(id);
        log.info("已向订单{}发送取餐提醒", id);
        return SaResult.ok("已提醒用户取餐");
    }

    /**
     * 7.9 获取当前用户待取餐订单数量
     */
    @GetMapping("/pending-count")
    @Operation(summary = "获取待取餐订单数量", description = "查询当前用户制作完成待取餐的订单数")
    public SaResult pendingCount() {
        Long userId = StpUtil.getLoginIdAsLong();
        Long count = tOrderService.getPendingCount(userId);
        Map<String, Long> data = new HashMap<>();
        data.put("count", count);
        return SaResult.data(data);
    }

    /**
     * 7.10 订单状态统计（不分页，独立于列表接口）
     */
    @GetMapping("/stats")
    @Operation(summary = "订单状态统计", description = "返回各状态订单数量，用于统计卡片（不分页）")
    public SaResult orderStats(@RequestParam(required = false) Long canteenId,
                                @RequestParam(required = false) Long windowId) {
        log.info("订单统计: canteenId={}, windowId={}", canteenId, windowId);
        Map<String, Long> stats = tOrderService.getOrderCountsByStatus(canteenId, windowId);
        return SaResult.data(stats);
    }

}
