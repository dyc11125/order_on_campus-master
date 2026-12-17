package com.dyc.ooc.mapper;

import com.dyc.ooc.domain.pojo.TOrder;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
* @author dyc
* @description 针对表【t_order(订单表)】的数据库操作Mapper
* @createDate 2026-06-15 18:44:50
* @Entity com.dyc.ooc.domain.pojo.TOrder
*/
@Mapper
public interface TOrderMapper extends BaseMapper<TOrder> {

    /**
     * 备餐建议取数：按「业务日」汇总某个窗口最近一段时间的有效订单份数。
     * <p>
     * 只统计已出餐/已取餐（status IN (2,3)）的订单。
     * 方案原文按 (日期, 窗口, 时段) 分组；但接口没有时段参数、建议量是"当天备多少"，
     * 按时段分组会把不同时段混进同一个分布，统计口径不成立。这里按天汇总（跨时段求和）。
     */
    @Select("""
            SELECT DATE(o.create_time) AS bizDate, SUM(od.quantity) AS qty
            FROM t_order o
            JOIN t_order_detail od ON od.order_id = o.id
            WHERE o.window_id = #{windowId}
              AND o.status IN (2, 3)
              AND o.create_time >= #{start}
              AND o.create_time < #{end}
            GROUP BY DATE(o.create_time)
            ORDER BY bizDate
            """)
    List<Map<String, Object>> selectDailyPrepQuantities(@Param("windowId") Long windowId,
                                                        @Param("start") LocalDateTime start,
                                                        @Param("end") LocalDateTime end);
}




