package com.dyc.ooc.domain.vo;

import lombok.Data;
import java.util.List;
import java.util.Map;

/**
 * 评价分页视图对象 — 窗口评价列表（含评分统计）
 */
@Data
public class EvaluationPageVO {
    private List<EvaluationVO> records;
    private Double avgRating;
    private Long totalCount;
    private Map<String, Integer> ratingDistribution;
}
