package com.dyc.ooc.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dyc.ooc.domain.pojo.TNotification;
import com.baomidou.mybatisplus.extension.service.IService;

/**
* @author dyc
* @description 针对表【t_notification(通知表)】的数据库操作Service
* @createDate 2026-06-15 18:44:49
*/
public interface TNotificationService extends IService<TNotification> {

    /**
     * 分页查询用户通知
     * @param userId 用户ID
     * @param isRead 是否已读（可选）
     * @param page 页码
     * @param size 每页条数
     * @return 分页结果
     */
    Page<TNotification> pageByUser(Long userId, Integer isRead, int page, int size);

    /**
     * 查询未读通知数量
     * @param userId 用户ID
     * @return 未读数
     */
    Long countUnread(Long userId);

    /**
     * 标记单条通知已读
     * @param id 通知ID
     * @param userId 用户ID
     * @return 是否成功
     */
    boolean markAsRead(Long id, Long userId);

    /**
     * 一键全部已读
     * @param userId 用户ID
     * @return 是否成功
     */
    boolean markAllAsRead(Long userId);

}
