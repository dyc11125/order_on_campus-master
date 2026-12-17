package com.dyc.ooc.controller;

import cn.dev33.satoken.annotation.SaCheckRole;
import cn.dev33.satoken.annotation.SaMode;
import cn.dev33.satoken.stp.StpUtil;
import cn.dev33.satoken.util.SaResult;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dyc.ooc.domain.dto.ComplaintHandleDTO;
import com.dyc.ooc.domain.pojo.TCanteen;
import com.dyc.ooc.domain.pojo.TComplaint;
import com.dyc.ooc.domain.pojo.TNotification;
import com.dyc.ooc.domain.pojo.TOrder;
import com.dyc.ooc.domain.pojo.TWindow;
import com.dyc.ooc.mapper.TComplaintMapper;
import com.dyc.ooc.service.TCanteenService;
import com.dyc.ooc.service.TNotificationService;
import com.dyc.ooc.service.TOrderService;
import com.dyc.ooc.service.TWindowService;
import com.dyc.ooc.util.ComplaintPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 投诉工单：学生提交 / 我的投诉 / 商户与平台列表 / 处理
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/complaints")
@Tag(name = "投诉工单", description = "投诉提交、查询与处理")
public class ComplaintController {

    private static final Set<String> TYPES =
            Set.of("food_safety", "quality", "timeout", "service");

    @Autowired
    private TComplaintMapper complaintMapper;

    @Autowired
    private TWindowService windowService;

    @Autowired
    private TCanteenService canteenService;

    @Autowired
    private TOrderService orderService;

    @Autowired
    private TNotificationService notificationService;

    /**
     * 学生提交投诉。提交成功后写一条 system 通知给商户（窗口管理员优先，回退食堂管理员）。
     */
    @PostMapping
    @SaCheckRole("student")
    @Operation(summary = "提交投诉")
    public SaResult submit(@RequestBody TComplaint request) {
        if (request.getWindowId() == null) {
            return SaResult.error("窗口ID不能为空");
        }
        TWindow window = windowService.getById(request.getWindowId());
        if (window == null) {
            return SaResult.error("窗口不存在");
        }
        if (request.getType() == null || !TYPES.contains(request.getType())) {
            return SaResult.error("投诉类型不合法");
        }
        if (request.getContent() == null || request.getContent().isBlank()) {
            return SaResult.error("投诉内容不能为空");
        }
        if (request.getContent().length() > 500) {
            return SaResult.error("投诉内容不能超过 500 字");
        }
        if (request.getImages() != null && request.getImages().length() > 1000) {
            return SaResult.error("图片地址过长");
        }

        Long userId = StpUtil.getLoginIdAsLong();
        // 关联订单时校验归属与窗口，防止拿别人的订单投诉
        if (request.getOrderId() != null) {
            TOrder order = orderService.getById(request.getOrderId());
            if (order == null || !order.getUserId().equals(userId)) {
                return SaResult.error("订单不存在或无权投诉");
            }
            if (!order.getWindowId().equals(request.getWindowId())) {
                return SaResult.error("订单与投诉窗口不匹配");
            }
        }

        TComplaint complaint = new TComplaint();
        complaint.setOrderId(request.getOrderId());
        complaint.setUserId(userId);
        complaint.setWindowId(request.getWindowId());
        complaint.setType(request.getType());
        complaint.setContent(request.getContent().trim());
        complaint.setImages(request.getImages());
        complaint.setStatus(0);
        complaint.setCreateTime(LocalDateTime.now());
        complaintMapper.insert(complaint);

        notifyMerchant(window, complaint);
        log.info("学生 {} 提交投诉 id={}, windowId={}, type={}",
                userId, complaint.getId(), complaint.getWindowId(), complaint.getType());
        return SaResult.data(complaint.getId());
    }

    /**
     * 我的投诉（学生）。
     */
    @GetMapping("/my")
    @SaCheckRole("student")
    @Operation(summary = "我的投诉")
    public SaResult my() {
        Long userId = StpUtil.getLoginIdAsLong();
        List<TComplaint> list = complaintMapper.selectList(
                new LambdaQueryWrapper<TComplaint>()
                        .eq(TComplaint::getUserId, userId)
                        .orderByDesc(TComplaint::getCreateTime));
        fillWindowNames(list);
        return SaResult.data(list);
    }

    /**
     * 投诉列表。商户只能看本食堂（含直接分配给自己的窗口）；平台可看全部。
     */
    @GetMapping
    @SaCheckRole(value = {"canteen_admin", "system_admin"}, mode = SaMode.OR)
    @Operation(summary = "投诉列表", description = "商户只能看本食堂，平台可看全部")
    public SaResult list(@RequestParam(value = "status", required = false) Integer status,
                         @RequestParam(value = "windowId", required = false) Long windowId) {
        LambdaQueryWrapper<TComplaint> wrapper = new LambdaQueryWrapper<>();
        if (status != null) {
            wrapper.eq(TComplaint::getStatus, status);
        }

        if (!StpUtil.hasRole("system_admin")) {
            Set<Long> allowed = managedWindowIds(StpUtil.getLoginIdAsLong());
            if (windowId != null) {
                if (!allowed.contains(windowId)) {
                    return SaResult.error("无权查看该窗口投诉").setCode(403);
                }
                wrapper.eq(TComplaint::getWindowId, windowId);
            } else {
                if (allowed.isEmpty()) {
                    return SaResult.data(Collections.emptyList());
                }
                wrapper.in(TComplaint::getWindowId, allowed);
            }
        } else if (windowId != null) {
            wrapper.eq(TComplaint::getWindowId, windowId);
        }

        wrapper.orderByDesc(TComplaint::getCreateTime);
        List<TComplaint> list = complaintMapper.selectList(wrapper);
        fillWindowNames(list);
        return SaResult.data(list);
    }

    /**
     * 处理投诉。
     * <p>
     * 硬规则：食品安全类只能由 system_admin 判定——商户自审的话「放心点餐」就不成立。
     * 这条规则写在方法体第一段，不依赖注解。
     */
    @PutMapping("/{id}/handle")
    @SaCheckRole(value = {"canteen_admin", "system_admin"}, mode = SaMode.OR)
    @Operation(summary = "处理投诉", description = "食品安全类仅平台可判定")
    public SaResult handle(@PathVariable("id") Long id, @RequestBody ComplaintHandleDTO body) {
        TComplaint complaint = complaintMapper.selectById(id);
        if (complaint == null) {
            return SaResult.error("投诉不存在");
        }
        boolean systemAdmin = StpUtil.hasRole("system_admin");
        // 平台账号不需要查管辖范围，避免多一次查询
        boolean managedWindow = systemAdmin
                || managedWindowIds(StpUtil.getLoginIdAsLong()).contains(complaint.getWindowId());
        ComplaintPermission.Deny deny =
                ComplaintPermission.check(complaint.getType(), systemAdmin, managedWindow);
        if (deny == ComplaintPermission.Deny.FOOD_SAFETY_ONLY_PLATFORM) {
            // 项目统一返回风格：HTTP 仍 200，403 是响应体里的业务码；前端按 res.code 判断
            return SaResult.error("食品安全类投诉仅平台可判定").setCode(403);
        }
        if (deny == ComplaintPermission.Deny.NOT_MANAGED_WINDOW) {
            return SaResult.error("无权处理该窗口投诉").setCode(403);
        }
        if (complaint.getStatus() != null && complaint.getStatus() >= 2) {
            return SaResult.error("该投诉已处理");
        }
        Integer status = body == null ? null : body.getStatus();
        if (status == null || (status != 2 && status != 3 && status != 4)) {
            return SaResult.error("处理状态仅支持 2成立 / 3不成立 / 4关闭");
        }
        if (body.getHandleResult() != null && body.getHandleResult().length() > 500) {
            return SaResult.error("处理说明不能超过 500 字");
        }

        complaint.setStatus(status);
        complaint.setHandlerId(StpUtil.getLoginIdAsLong());
        complaint.setHandleResult(body.getHandleResult());
        complaint.setHandleTime(LocalDateTime.now());
        complaintMapper.updateById(complaint);
        log.info("投诉 {} 处理完成 status={}, handler={}", id, status, complaint.getHandlerId());
        return SaResult.ok("处理完成");
    }

    // ==================== 私有辅助 ====================

    /**
     * 当前管理员能管的窗口：直接分配给该管理员的窗口 + 其管理的食堂下的所有窗口。
     */
    private Set<Long> managedWindowIds(Long userId) {
        List<TCanteen> canteens = canteenService.list(
                new LambdaQueryWrapper<TCanteen>().eq(TCanteen::getAdminId, userId));
        Set<Long> canteenIds = canteens.stream()
                .map(TCanteen::getId)
                .collect(Collectors.toSet());

        LambdaQueryWrapper<TWindow> wrapper = new LambdaQueryWrapper<>();
        if (canteenIds.isEmpty()) {
            wrapper.eq(TWindow::getAdminId, userId);
        } else {
            wrapper.eq(TWindow::getAdminId, userId)
                    .or()
                    .in(TWindow::getCanteenId, canteenIds);
        }
        return windowService.list(wrapper).stream()
                .map(TWindow::getId)
                .collect(Collectors.toSet());
    }

    private void fillWindowNames(List<TComplaint> list) {
        if (list == null || list.isEmpty()) {
            return;
        }
        Set<Long> windowIds = list.stream()
                .map(TComplaint::getWindowId)
                .collect(Collectors.toSet());
        Map<Long, String> nameById = windowService.listByIds(windowIds).stream()
                .collect(Collectors.toMap(TWindow::getId, TWindow::getName));
        for (TComplaint c : list) {
            c.setWindowName(nameById.get(c.getWindowId()));
        }
    }

    /**
     * 写 system 通知给商户：窗口单独分配过管理员优先，否则回退食堂管理员。
     */
    private void notifyMerchant(TWindow window, TComplaint complaint) {
        Long adminId = window.getAdminId();
        if (adminId == null && window.getCanteenId() != null) {
            TCanteen canteen = canteenService.getById(window.getCanteenId());
            if (canteen != null) {
                adminId = canteen.getAdminId();
            }
        }
        if (adminId == null) {
            log.warn("投诉 {} 未找到可通知的商户管理员（windowId={}）", complaint.getId(), window.getId());
            return;
        }
        TNotification notification = new TNotification();
        notification.setUserId(adminId);
        notification.setOrderId(complaint.getOrderId());
        notification.setTitle("新投诉工单");
        notification.setContent("窗口「" + window.getName() + "」收到一条"
                + typeLabel(complaint.getType()) + "投诉，请及时处理");
        notification.setType("system");
        notification.setIsRead(0);
        notification.setCreateTime(new Date());
        notificationService.save(notification);
    }

    private static String typeLabel(String type) {
        return switch (type) {
            case "food_safety" -> "食品安全";
            case "quality" -> "餐品质量";
            case "timeout" -> "出餐超时";
            case "service" -> "服务态度";
            default -> type;
        };
    }
}