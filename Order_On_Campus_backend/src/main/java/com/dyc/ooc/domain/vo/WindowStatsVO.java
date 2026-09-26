package com.dyc.ooc.domain.vo;

import lombok.Data;
import java.math.BigDecimal;
import java.util.List;

/**
 * 窗口统计视图对象 — 食堂管理员端统计数据
 */
@Data
public class WindowStatsVO {
    /** 今日订单数 */
    private Long todayOrderCount;
    /** 今日营业额 */
    private BigDecimal todayTotalAmount;
    /** 待处理订单数 */
    private Long pendingOrders;
    /** 热销菜品排行 */
    private List<TopDish> topDishes;
    /** 取餐时段分布 */
    private List<TimeSlotDistribution> timeSlotDistribution;
    /** 近7天订单趋势 */
    private List<DailyTrend> weeklyTrend;

    @Data
    public static class TopDish {
        private String name;
        private Integer sales;
    }

    @Data
    public static class TimeSlotDistribution {
        private String slot;
        private Integer count;
    }

    @Data
    public static class DailyTrend {
        private String date;
        private Integer count;
    }
}
