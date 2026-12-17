package com.dyc.ooc.util;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 评分/榜单/分位数的纯逻辑单测：不依赖 Spring、MySQL、Redis。
 */
class ScoreCalculatorTest {

    private static final BigDecimal PRIOR_WEIGHT = BigDecimal.valueOf(20);
    private static final BigDecimal PRIOR_MEAN = new BigDecimal("3.0");

    @Test
    void bayesSmoothsSingleFiveStar() {
        // (20*3.0 + 5*1.0) / (20 + 1.0) = 3.095 → 3.10
        assertEquals(new BigDecimal("3.10"),
                ScoreCalculator.bayes(PRIOR_MEAN, PRIOR_WEIGHT, 1.0, 5.0));
    }

    @Test
    void bayesThirtyFourStars() {
        // (20*3.0 + 30*4) / (20 + 30) = 3.60
        assertEquals(new BigDecimal("3.60"),
                ScoreCalculator.bayes(PRIOR_MEAN, PRIOR_WEIGHT, 30.0, 120.0));
    }

    @Test
    void bayesUsesDecayedWeight() {
        // 120 天前的 5 星权重 0.5：(60 + 2.5) / 20.5 = 3.0488 → 3.05
        assertEquals(new BigDecimal("3.05"),
                ScoreCalculator.bayes(PRIOR_MEAN, PRIOR_WEIGHT, 0.5, 2.5));
    }

    @Test
    void bayesWithoutSamplesReturnsPriorMean() {
        assertEquals(new BigDecimal("3.00"),
                ScoreCalculator.bayes(PRIOR_MEAN, PRIOR_WEIGHT, 0, 0));
    }

    @Test
    void finalScoreWithoutPenalty() {
        // 0.85*3.10 + 0.15*5 = 3.385 → 3.39
        assertEquals(new BigDecimal("3.39"),
                ScoreCalculator.finalScore(new BigDecimal("3.10"), BigDecimal.ZERO,
                        new BigDecimal("0.85"), new BigDecimal("0.15")));
    }

    @Test
    void finalScoreWithPenalty() {
        // 0.85*3.10 + 0.15*5*(1-0.9) = 2.71
        assertEquals(new BigDecimal("2.71"),
                ScoreCalculator.finalScore(new BigDecimal("3.10"), new BigDecimal("0.900"),
                        new BigDecimal("0.85"), new BigDecimal("0.15")));
    }

    @Test
    void percentileP50AndP90() {
        List<Integer> sorted = List.of(2, 2, 2, 2, 2, 2, 3, 4);
        assertEquals(2, ScoreCalculator.percentile(sorted, 50));
        assertEquals(4, ScoreCalculator.percentile(sorted, 90));
    }

    @Test
    void percentileBounds() {
        List<Integer> sorted = List.of(1, 2, 3, 4, 5, 6, 7, 8, 9, 10);
        assertEquals(1, ScoreCalculator.percentile(sorted, 0));
        assertEquals(5, ScoreCalculator.percentile(sorted, 50));
        assertEquals(9, ScoreCalculator.percentile(sorted, 90));
        assertEquals(10, ScoreCalculator.percentile(sorted, 100));
    }

    @Test
    void percentileEmptyThrows() {
        assertThrows(IllegalArgumentException.class,
                () -> ScoreCalculator.percentile(List.of(), 50));
    }

    @Test
    void topThreeNeverRotate() {
        for (int week = 1; week <= 53; week++) {
            for (int rank = 1; rank <= 3; rank++) {
                assertEquals(rank, ScoreCalculator.displayOrder(rank, week));
            }
        }
    }

    @Test
    void ranksFourToTenRotateByWeek() {
        assertEquals(5, ScoreCalculator.displayOrder(4, 50));
        assertEquals(6, ScoreCalculator.displayOrder(4, 51));
        assertEquals(7, ScoreCalculator.displayOrder(6, 50));
        assertEquals(8, ScoreCalculator.displayOrder(6, 51));
    }

    @Test
    void rotationIsPermutationOfFourToTen() {
        for (int week : new int[]{50, 51, 53}) {
            Set<Integer> seen = new HashSet<>();
            for (int rank = 4; rank <= 10; rank++) {
                seen.add(ScoreCalculator.displayOrder(rank, week));
            }
            assertEquals(7, seen.size());
            for (int pos = 4; pos <= 10; pos++) {
                assertTrue(seen.contains(pos));
            }
        }
    }
}