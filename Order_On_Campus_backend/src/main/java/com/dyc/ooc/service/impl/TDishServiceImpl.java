package com.dyc.ooc.service.impl;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.dyc.ooc.domain.pojo.TDish;
import com.dyc.ooc.domain.pojo.TWindow;
import com.dyc.ooc.service.TDishService;
import com.dyc.ooc.mapper.TDishMapper;
import com.dyc.ooc.mapper.TWindowMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
* @author dyc
* @description 针对表【t_dish(菜品表)】的数据库操作Service实现
* @createDate 2026-06-15 18:44:49
*/
@Service
public class TDishServiceImpl extends ServiceImpl<TDishMapper, TDish>
    implements TDishService{

    @Autowired
    private TDishMapper tDishMapper;

    @Autowired
    private TWindowMapper tWindowMapper;

    @Override
    public Page<TDish> listById(Integer windowId, Integer status, Integer currentPage, Integer pageSize) {
        Page<TDish> tDishPage = new Page<>(currentPage, pageSize);
        LambdaQueryWrapper<TDish> tDishLambdaQueryWrapper = new LambdaQueryWrapper<>();
        tDishLambdaQueryWrapper.eq(TDish::getWindowId, windowId);
        // 学生端：status=1 只看上架且有库存的菜品
        if (status != null) {
            tDishLambdaQueryWrapper.eq(TDish::getStatus, status);
            if (status == 1) {
                tDishLambdaQueryWrapper.gt(TDish::getStock, 0);
            }
        }
        tDishLambdaQueryWrapper.orderByDesc(TDish::getSales);
        Page<TDish> tDishPage1 = tDishMapper.selectPage(tDishPage, tDishLambdaQueryWrapper);
        tDishPage1.getRecords().forEach(tDish -> {
            tDish.setCreateTime(null);
            tDish.setUpdateTime(null);
        });
        return tDishPage1;
    }

    @Override
    @CacheEvict(cacheNames = "dish", allEntries = true)
    public int addDish(TDish tDish) {
        tDish.setCreateTime(LocalDateTime.now());
        tDish.setUpdateTime(LocalDateTime.now());
        return tDishMapper.insert(tDish);
    }

    @Override
    public Page<TDish> listByCanteen(Long canteenId, Integer status, String category, Integer currentPage, Integer pageSize) {

        // 查出该食堂下所有窗口ID
        LambdaQueryWrapper<TWindow> winWrapper = new LambdaQueryWrapper<>();
        winWrapper.eq(TWindow::getCanteenId, canteenId);
        List<TWindow> windows = tWindowMapper.selectList(winWrapper);
        List<Long> windowIds = windows.stream().map(TWindow::getId).collect(Collectors.toList());

        Page<TDish> page = new Page<>(currentPage, pageSize);
        if (windowIds.isEmpty()) {
            return page;
        }

        LambdaQueryWrapper<TDish> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(TDish::getWindowId, windowIds);
        if (status != null) {
            wrapper.eq(TDish::getStatus, status);
        }
        if (category != null && !category.isEmpty()) {
            wrapper.eq(TDish::getCategory, category);
        }
        wrapper.orderByDesc(TDish::getCreateTime);

        Page<TDish> result = tDishMapper.selectPage(page, wrapper);
        result.getRecords().forEach(d -> {
            d.setCreateTime(null);
            d.setUpdateTime(null);
        });
        return result;
    }

    @Override
    public Page<TDish> listAll(Integer status, String category, Integer currentPage, Integer pageSize) {
        Page<TDish> page = new Page<>(currentPage, pageSize);
        LambdaQueryWrapper<TDish> wrapper = new LambdaQueryWrapper<>();
        if (status != null) {
            wrapper.eq(TDish::getStatus, status);
            if (status == 1) {
                wrapper.gt(TDish::getStock, 0);
            }
        }
        if (category != null && !category.isEmpty()) {
            wrapper.eq(TDish::getCategory, category);
        }
        wrapper.orderByDesc(TDish::getSales);
        Page<TDish> result = tDishMapper.selectPage(page, wrapper);
        result.getRecords().forEach(d -> {
            d.setCreateTime(null);
            d.setUpdateTime(null);
        });
        return result;
    }

    @Override
    @Cacheable(cacheNames = "dish", key = "'stats:' + #canteenId + ':' + #windowId")
    public Map<String, Object> getDishStats(Long canteenId, Long windowId) {
        LambdaQueryWrapper<TDish> wrapper = new LambdaQueryWrapper<>();

        if (canteenId != null) {
            // 查该食堂所有窗口ID
            LambdaQueryWrapper<TWindow> winWrapper = new LambdaQueryWrapper<>();
            winWrapper.eq(TWindow::getCanteenId, canteenId);
            List<TWindow> windows = tWindowMapper.selectList(winWrapper);
            List<Long> windowIds = windows.stream().map(TWindow::getId).collect(Collectors.toList());
            if (windowIds.isEmpty()) {
                Map<String, Object> empty = new HashMap<>();
                empty.put("total", 0L); empty.put("online", 0L);
                empty.put("lowStock", 0L); empty.put("soldOut", 0L);
                return empty;
            }
            wrapper.in(TDish::getWindowId, windowIds);
        } else if (windowId != null) {
            wrapper.eq(TDish::getWindowId, windowId);
        }

        List<TDish> all = tDishMapper.selectList(wrapper);

        Map<String, Object> stats = new HashMap<>();
        stats.put("total", (long) all.size());
        stats.put("online", all.stream().filter(d -> d.getStatus() != null && d.getStatus() == 1).count());
        stats.put("lowStock", all.stream().filter(d -> d.getStock() != null && d.getStock() > 0 && d.getStock() < 10).count());
        stats.put("soldOut", all.stream().filter(d -> d.getStock() != null && d.getStock() <= 0).count());
        return stats;
    }

    // ========== 写入操作 → 清除菜品缓存 ==========

    @Override
    @CacheEvict(cacheNames = "dish", allEntries = true)
    public boolean save(TDish entity) {
        return super.save(entity);
    }

    @Override
    @CacheEvict(cacheNames = "dish", allEntries = true)
    public boolean updateById(TDish entity) {
        return super.updateById(entity);
    }

    @Override
    @CacheEvict(cacheNames = "dish", allEntries = true)
    public boolean update(Wrapper<TDish> updateWrapper) {
        return super.update(updateWrapper);
    }

    @Override
    @CacheEvict(cacheNames = "dish", allEntries = true)
    public boolean removeById(Serializable id) {
        return super.removeById(id);
    }
}
