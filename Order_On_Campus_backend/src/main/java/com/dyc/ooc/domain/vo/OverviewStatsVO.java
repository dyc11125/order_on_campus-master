package com.dyc.ooc.domain.vo;

import lombok.Data;
import java.math.BigDecimal;
import java.util.List;

/**
 * 全局统计视图对象 — 系统管理员端统计数据
 */
@Data
public class OverviewStatsVO {
    /** 用户总数 */
    private Long totalUsers;
    /** 食堂总数 */
    private Long totalCanteens;
    /** 窗口总数 */
    private Long totalWindows;
    /** 历史总订单数 */
    private Long totalOrders;
    /** 今日订单数 */
    private Long todayOrders;
    /** 平均订单金额 */
    private BigDecimal avgOrderAmount;
    /** 窗口评分排行 */
    private List<WindowRanking> windowRatingRanking;
    /** 近30天订单趋势 */
    private List<DailyTrend> monthlyOrderTrend;

    @Data
    public static class WindowRanking {
        private String windowName;
        private Double avgRating;
        private Integer orderCount;
    }

    @Data
    public static class DailyTrend {
        private String date;
        private Integer count;
    }
}
