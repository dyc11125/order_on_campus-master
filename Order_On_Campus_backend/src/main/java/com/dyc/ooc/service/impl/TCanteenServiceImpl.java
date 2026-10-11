package com.dyc.ooc.service.impl;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.dyc.ooc.domain.pojo.TCanteen;
import com.dyc.ooc.domain.pojo.TUser;
import com.dyc.ooc.domain.pojo.TWindow;
import com.dyc.ooc.service.TCanteenService;
import com.dyc.ooc.mapper.TCanteenMapper;
import com.dyc.ooc.mapper.TUserMapper;
import com.dyc.ooc.mapper.TWindowMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

    // 基类 ServiceImpl 的 log 是 org.apache.ibatis.logging.Log（无 info 方法），此处单独用 SLF4J
    private static final org.slf4j.Logger logger = org.slf4j.LoggerFactory.getLogger(TCanteenServiceImpl.class);

    @Autowired
    private TCanteenMapper tCanteenMapper;

    @Autowired
    private TWindowMapper tWindowMapper;

    @Autowired
    private TUserMapper tUserMapper;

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
            // 列表展示字段：窗口数
            LambdaQueryWrapper<TWindow> winWrapper = new LambdaQueryWrapper<>();
            winWrapper.eq(TWindow::getCanteenId, tCanteen.getId());
            tCanteen.setWindowCount(tWindowMapper.selectCount(winWrapper).intValue());
            // 列表展示字段：管理员姓名（未分配为 null，前端显示"未分配"）
            if (tCanteen.getAdminId() != null) {
                TUser admin = tUserMapper.selectById(tCanteen.getAdminId());
                if (admin != null) {
                    tCanteen.setAdminName(admin.getRealName() != null && !admin.getRealName().isEmpty()
                            ? admin.getRealName() : admin.getUsername());
                }
            }
        });
        return tCanteenPage1;
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = {"canteen"}, allEntries = true)
    public void assignAdmin(Long canteenId, Long adminId) {
        TCanteen canteen = tCanteenMapper.selectById(canteenId);
        if (canteen == null) {
            throw new RuntimeException("食堂不存在");
        }

        // 一个管理员只能管理一个食堂：先解除其旧食堂的绑定（t_canteen.admin_id 有唯一索引兜底）
        LambdaQueryWrapper<TCanteen> oldWrapper = new LambdaQueryWrapper<>();
        oldWrapper.eq(TCanteen::getAdminId, adminId);
        TCanteen oldCanteen = tCanteenMapper.selectOne(oldWrapper);
        if (oldCanteen != null && !oldCanteen.getId().equals(canteenId)) {
            LambdaUpdateWrapper<TCanteen> clearWrapper = new LambdaUpdateWrapper<>();
            clearWrapper.eq(TCanteen::getId, oldCanteen.getId()).set(TCanteen::getAdminId, null);
            tCanteenMapper.update(null, clearWrapper);
        }

        // 新食堂绑定管理员（窗口管理员在查询时按所属食堂回退显示，无需写库级联）
        canteen.setAdminId(adminId);
        canteen.setUpdateTime(LocalDateTime.now());
        updateByIdd(canteen);

        logger.info("食堂{}分配管理员{}", canteenId, adminId);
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
