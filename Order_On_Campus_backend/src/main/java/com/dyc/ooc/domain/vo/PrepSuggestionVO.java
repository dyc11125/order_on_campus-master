package com.dyc.ooc.domain.vo;

import lombok.Data;

/**
 * 备餐建议响应
 */
@Data
public class PrepSuggestionVO {

    /**
     * 建议备餐量（= p90）；样本不足时为 null
     */
    private Integer suggestQty;

    /**
     * 每日备餐量中位数；样本不足时为 null
     */
    private Integer p50;

    /**
     * 每日备餐量 90 分位；样本不足时为 null
     */
    private Integer p90;

    /**
     * 最近 28 天的有效样本天数
     */
    private Integer samples;

    /**
     * 模型生成的可执行建议；样本不足或模型失败时为 null
     */
    private String advice;

    /**
     * 模型调用失败降级：true 表示只有数值、没有建议
     */
    private boolean degraded;
}