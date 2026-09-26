package com.dyc.ooc.service.impl;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.dyc.ooc.domain.pojo.TCanteen;
import com.dyc.ooc.service.TCanteenService;
import com.dyc.ooc.mapper.TCanteenMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
* @author dyc
* @description 针对表【t_canteen(食堂表)】的数据库操作Service实现
* @createDate 2026-06-15 18:44:49
*/
@Service
public class TCanteenServiceImpl extends ServiceImpl<TCanteenMapper, TCanteen>
    implements TCanteenService{

    @Autowired
    private TCanteenMapper tCanteenMapper;

    // ========== 读取缓存 ==========

    @Override
    @Cacheable(cacheNames = "canteen", key = "'all'")
    public List<TCanteen> list() {
        return super.list();
    }

    @Override
    @Cacheable(cacheNames = "canteen", key = "#id")
    public TCanteen getById(Serializable id) {
        return super.getById(id);
    }

    @Override
    public Page<TCanteen> getCanteensStatusIsTrue(Integer status, Integer current, Integer size) {
        Page<TCanteen> tCanteenPage = new Page<>(current, size);
        LambdaQueryWrapper<TCanteen> tCanteenLambdaQueryWrapper = new LambdaQueryWrapper<>();
        LambdaQueryWrapper<TCanteen> eq = tCanteenLambdaQueryWrapper.eq(status != null, TCanteen::getStatus, status);
        Page<TCanteen> tCanteenPage1 = tCanteenMapper.selectPage(tCanteenPage, eq);
        tCanteenPage1.getRecords().forEach(tCanteen -> {
            tCanteen.setCreateTime(null);
            tCanteen.setUpdateTime(null);
        });
        return tCanteenPage1;
    }

    // ========== 写入操作 → 清除缓存 ==========

    @Override
    @CacheEvict(cacheNames = "canteen", allEntries = true)
    public boolean save(TCanteen entity) {
        return super.save(entity);
    }

    @Override
    @CacheEvict(cacheNames = "canteen", allEntries = true)
    public boolean updateById(TCanteen entity) {
        return super.updateById(entity);
    }

    @Override
    @CacheEvict(cacheNames = "canteen", allEntries = true)
    public boolean update(Wrapper<TCanteen> updateWrapper) {
        return super.update(updateWrapper);
    }

    @Override
    @CacheEvict(cacheNames = "canteen", allEntries = true)
    public boolean removeById(Serializable id) {
        return super.removeById(id);
    }

    @Override
    @CacheEvict(cacheNames = "canteen", allEntries = true)
    public boolean updateByIdd(TCanteen tCanteen) {
        tCanteen.setUpdateTime(LocalDateTime.now());
        return tCanteenMapper.updateById(tCanteen) > 0;
    }
}
