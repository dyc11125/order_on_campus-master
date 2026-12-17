package com.dyc.ooc.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * 平台化评分的纯计算函数：不依赖 Spring / DB，便于单测。
 * 口径与 ScoreRecalcTask、RankingController、PrepSuggestionServiceImpl 共用，避免三处各写一份。
 */
public final class ScoreCalculator {

    private ScoreCalculator() {
    }

    /**
     * 贝叶斯平滑：{@code bayes = (priorWeight*priorMean + Σ rating*weight) / (priorWeight + Σ weight)}。
     * 无有效评价（weightSum &lt;= 0）时直接返回先验均分。
     */
    public static BigDecimal bayes(BigDecimal priorMean, BigDecimal priorWeight,
                                   double weightSum, double weightedRatingSum) {
        BigDecimal mean = priorMean == null ? BigDecimal.ZERO : priorMean;
        if (weightSum <= 0) {
            return mean.setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal numerator = priorWeight.multiply(mean)
                .add(BigDecimal.valueOf(weightedRatingSum));
        BigDecimal denominator = priorWeight.add(BigDecimal.valueOf(weightSum));
        return numerator.divide(denominator, 2, RoundingMode.HALF_UP);
    }

    /**
     * 最终分：{@code final = bayesWeight*bayes + penaltyWeight*5*(1-penalty)}。
     */
    public static BigDecimal finalScore(BigDecimal bayes, BigDecimal penalty,
                                        BigDecimal bayesWeight, BigDecimal penaltyWeight) {
        BigDecimal safeBayes = bayes == null ? BigDecimal.ZERO : bayes;
        BigDecimal safePenalty = penalty == null ? BigDecimal.ZERO : penalty;
        return bayesWeight.multiply(safeBayes)
                .add(penaltyWeight.multiply(
                        BigDecimal.valueOf(5).multiply(BigDecimal.ONE.subtract(safePenalty))))
                .setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * 最近秩百分位。要求 {@code sorted} 非空且升序。
     */
    public static int percentile(List<Integer> sorted, int p) {
        if (sorted == null || sorted.isEmpty()) {
            throw new IllegalArgumentException("percentile requires non-empty samples");
        }
        int idx = (int) Math.ceil(p / 100.0 * sorted.size()) - 1;
        idx = Math.max(0, Math.min(idx, sorted.size() - 1));
        return sorted.get(idx);
    }

    /**
     * 榜单展示位置：前 3 名固定；第 4–10 名在 4..10 内按周序号循环平移。
     */
    public static int displayOrder(int rankNo, int weekIndex) {
        return rankNo <= 3 ? rankNo : 4 + Math.floorMod(rankNo - 4 + weekIndex, 7);
    }
}