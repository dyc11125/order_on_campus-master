package com.dyc.ooc.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dyc.ooc.domain.pojo.TDish;
import com.baomidou.mybatisplus.extension.service.IService;

/**
* @author dyc
* @description 针对表【t_dish(菜品表)】的数据库操作Service
* @createDate 2026-06-15 18:44:49
*/
public interface TDishService extends IService<TDish> {

    Page<TDish> listById(Integer windowId, Integer status, Integer currentPage, Integer pageSize);

    /**
     * 按食堂分页查询菜品（支持状态、分类筛选）
     */
    Page<TDish> listByCanteen(Long canteenId, Integer status, String category, Integer currentPage, Integer pageSize);

    /**
     * 全量分页查询菜品（不带窗口/食堂条件，供系统管理员的秒杀活动等跨窗口场景使用）
     */
    Page<TDish> listAll(Integer status, String category, Integer currentPage, Integer pageSize);

    /**
     * 菜品统计（不分页）
     * @return {total, online, lowStock, soldOut}
     */
    java.util.Map<String, Object> getDishStats(Long canteenId, Long windowId);

    /**
     * 新增菜品
     * @param tDish 菜品信息
     * @return 影响行数
     */
    int addDish(TDish tDish);
}
