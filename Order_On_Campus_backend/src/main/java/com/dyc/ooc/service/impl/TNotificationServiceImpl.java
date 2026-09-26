package com.dyc.ooc.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.dyc.ooc.domain.pojo.TNotification;
import com.dyc.ooc.service.TNotificationService;
import com.dyc.ooc.mapper.TNotificationMapper;
import org.springframework.stereotype.Service;

/**
* @author dyc
* @description 针对表【t_notification(通知表)】的数据库操作Service实现
* @createDate 2026-06-15 18:44:49
*/
@Service
public class TNotificationServiceImpl extends ServiceImpl<TNotificationMapper, TNotification>
    implements TNotificationService{

    @Override
    public Page<TNotification> pageByUser(Long userId, Integer isRead, int page, int size) {
        LambdaQueryWrapper<TNotification> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TNotification::getUserId, userId);
        if (isRead != null) {
            wrapper.eq(TNotification::getIsRead, isRead);
        }
        wrapper.orderByDesc(TNotification::getCreateTime);
        return this.page(new Page<>(page, size), wrapper);
    }

    @Override
    public Long countUnread(Long userId) {
        LambdaQueryWrapper<TNotification> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TNotification::getUserId, userId);
        wrapper.eq(TNotification::getIsRead, 0);
        return this.count(wrapper);
    }

    @Override
    public boolean markAsRead(Long id, Long userId) {
        LambdaUpdateWrapper<TNotification> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(TNotification::getId, id);
        wrapper.eq(TNotification::getUserId, userId);
        wrapper.set(TNotification::getIsRead, 1);
        return this.update(wrapper);
    }

    @Override
    public boolean markAllAsRead(Long userId) {
        LambdaUpdateWrapper<TNotification> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(TNotification::getUserId, userId);
        wrapper.eq(TNotification::getIsRead, 0);
        wrapper.set(TNotification::getIsRead, 1);
        return this.update(wrapper);
    }

}




