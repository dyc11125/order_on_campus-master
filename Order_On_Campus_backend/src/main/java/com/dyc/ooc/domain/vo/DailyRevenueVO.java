package com.dyc.ooc.domain.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 每日营业额统计视图对象 — 全局统计页按周展示
 */
@Data
public class DailyRevenueVO {
    /** 日期 MM-dd */
    private String date;
    /** 当日营业额（已支付订单合计） */
    private BigDecimal revenue;
}
