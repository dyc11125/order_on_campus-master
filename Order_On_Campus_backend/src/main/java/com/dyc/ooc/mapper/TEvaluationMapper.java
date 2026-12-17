package com.dyc.ooc.mapper;

import com.dyc.ooc.domain.pojo.TEvaluation;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Map;

/**
* @author dyc
* @description 针对表【t_evaluation(评价表)】的数据库操作Mapper
* @createDate 2026-06-15 18:44:49
* @Entity com.dyc.ooc.domain.pojo.TEvaluation
*/
@Mapper
public interface TEvaluationMapper extends BaseMapper<TEvaluation> {

    /**
     * 按窗口聚合用于评分/榜单的评价（口径见 docs/sql/migrate_platform_phase1.sql 决策 1）：
     * <ul>
     *   <li>只统计 {@code order_id IS NOT NULL} 的评价——无订单的窗口级评价仅用于详情展示，不入榜；</li>
     *   <li>同一订单多条评价只取最新一条——一单多评是允许的（submitEvaluation 注释），
     *       不去重会被"一单刷十条"；create_time 相同时按 id 倒序兜底；</li>
     *   <li>时间衰减：90 天内权重 1.0，90–180 天 0.5，更早 0.2。</li>
     * </ul>
     * 返回 keys：cnt / w_sum / w_rating_sum。
     */
    @Select("""
            SELECT COUNT(*) AS cnt,
                   SUM(CASE WHEN t.create_time >= DATE_SUB(NOW(), INTERVAL 90 DAY) THEN 1.0
                            WHEN t.create_time >= DATE_SUB(NOW(), INTERVAL 180 DAY) THEN 0.5
                            ELSE 0.2 END) AS w_sum,
                   SUM(t.rating * CASE WHEN t.create_time >= DATE_SUB(NOW(), INTERVAL 90 DAY) THEN 1.0
                            WHEN t.create_time >= DATE_SUB(NOW(), INTERVAL 180 DAY) THEN 0.5
                            ELSE 0.2 END) AS w_rating_sum
            FROM (
                SELECT e.*, ROW_NUMBER() OVER (PARTITION BY e.order_id ORDER BY e.create_time DESC, e.id DESC) rn
                FROM t_evaluation e
                WHERE e.window_id = #{windowId} AND e.order_id IS NOT NULL
            ) t
            WHERE t.rn = 1
            """)
    Map<String, Object> selectAggByWindow(@Param("windowId") Long windowId);
}




