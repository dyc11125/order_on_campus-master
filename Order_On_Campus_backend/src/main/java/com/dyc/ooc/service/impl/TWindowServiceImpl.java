package com.dyc.ooc.service.impl;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.dyc.ooc.domain.pojo.TWindow;
import com.dyc.ooc.service.TWindowService;
import com.dyc.ooc.mapper.TWindowMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
* @author dyc
* @description 针对表【t_window(窗口表)】的数据库操作Service实现
* @createDate 2026-06-15 18:44:50
*/
@Service
public class TWindowServiceImpl extends ServiceImpl<TWindowMapper, TWindow>
    implements TWindowService{

    @Autowired
    private TWindowMapper tWindowMapper;

    // ========== 读取缓存 ==========

    @Override
    @Cacheable(cacheNames = "window", key = "'canteen:'+#canteenId")
    public List<TWindow> listById(Long canteenId) {
        LambdaQueryWrapper<TWindow> tWindowLambdaQueryWrapper = new LambdaQueryWrapper<>();
        tWindowLambdaQueryWrapper.eq(canteenId != null, TWindow::getCanteenId, canteenId);
        List<TWindow> list = tWindowMapper.selectList(tWindowLambdaQueryWrapper);
        list.forEach(w -> {
            w.setCreateTime(null);
            w.setUpdateTime(null);
        });
        return list;
    }

    // ========== 写入操作 → 清除缓存 ==========

    @Override
    @CacheEvict(cacheNames = "window", allEntries = true)
    public int addWindowInfo(TWindow tWindow) {
        tWindow.setCreateTime(LocalDateTime.now());
        tWindow.setUpdateTime(LocalDateTime.now());
        tWindow.setStatus(1);
        tWindow.setSortOrder(1);
        return tWindowMapper.insert(tWindow);
    }

    @Override
    @CacheEvict(cacheNames = "window", allEntries = true)
    public int assignAdmin(Long windowId, Long adminId) {
        LambdaUpdateWrapper<TWindow> updateWrapper = new LambdaUpdateWrapper<>();
       updateWrapper.eq(TWindow::getId, windowId)
                .set(TWindow::getAdminId, adminId)
                .set(TWindow::getUpdateTime, LocalDateTime.now());
        return tWindowMapper.update(null, updateWrapper);
    }

    @Override
    @CacheEvict(cacheNames = "window", allEntries = true)
    public boolean save(TWindow entity) {
        return super.save(entity);
    }

    @Override
    @CacheEvict(cacheNames = "window", allEntries = true)
    public boolean updateById(TWindow entity) {
        return super.updateById(entity);
    }

    @Override
    @CacheEvict(cacheNames = "window", allEntries = true)
    public boolean removeById(Serializable id) {
        return super.removeById(id);
    }
}
