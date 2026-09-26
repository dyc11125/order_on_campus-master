package com.dyc.ooc.controller;

import cn.dev33.satoken.stp.StpUtil;
import cn.dev33.satoken.util.SaResult;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dyc.ooc.domain.pojo.TNotification;
import com.dyc.ooc.service.TNotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@Slf4j
@RequestMapping("/api/v1/notifications")
@Tag(name = "通知管理", description = "通知列表、未读数量、标记已读等相关接口")
public class NotificationController {

    @Autowired
    private TNotificationService tNotificationService;

    /**
     * 9.1 获取通知列表
     */
    @GetMapping
    @Operation(summary = "获取通知列表", description = "分页查询当前用户的通知，可按已读/未读筛选")
    public SaResult list(@RequestParam(required = false) Integer isRead,
                         @RequestParam(defaultValue = "1") int page,
                         @RequestParam(defaultValue = "20") int size) {
        Long userId = StpUtil.getLoginIdAsLong();
        Page<TNotification> result = tNotificationService.pageByUser(userId, isRead, page, size);
        return SaResult.data(result);
    }

    /**
     * 9.2 获取未读通知数量
     */
    @GetMapping("/unread-count")
    @Operation(summary = "获取未读通知数量", description = "查询当前用户的未读通知总数")
    public SaResult unreadCount() {
        Long userId = StpUtil.getLoginIdAsLong();
        Long count = tNotificationService.countUnread(userId);
        Map<String, Long> data = new HashMap<>();
        data.put("count", count);
        return SaResult.data(data);
    }

    /**
     * 9.3 标记通知已读
     */
    @PutMapping("/{id}/read")
    @Operation(summary = "标记通知已读", description = "将指定通知标记为已读")
    public SaResult markRead(@PathVariable Long id) {
        Long userId = StpUtil.getLoginIdAsLong();
        boolean result = tNotificationService.markAsRead(id, userId);
        return result ? SaResult.ok("标记已读成功") : SaResult.error("标记失败，通知不存在或无权操作");
    }

    /**
     * 9.4 一键已读
     */
    @PutMapping("/read-all")
    @Operation(summary = "一键已读", description = "将当前用户所有未读通知标记为已读")
    public SaResult markAllRead() {
        Long userId = StpUtil.getLoginIdAsLong();
        tNotificationService.markAllAsRead(userId);
        return SaResult.ok("全部已读成功");
    }

}
