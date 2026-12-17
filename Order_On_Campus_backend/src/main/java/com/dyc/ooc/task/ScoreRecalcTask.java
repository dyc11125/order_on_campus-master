package com.dyc.ooc.task;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dyc.ooc.domain.pojo.TMerchantScore;
import com.dyc.ooc.domain.pojo.TOrder;
import com.dyc.ooc.domain.pojo.TRankingSnapshot;
import com.dyc.ooc.domain.pojo.TWindow;
import com.dyc.ooc.mapper.TComplaintMapper;
import com.dyc.ooc.mapper.TEvaluationMapper;
import com.dyc.ooc.mapper.TMerchantScoreMapper;
import com.dyc.ooc.mapper.TOrderMapper;
import com.dyc.ooc.mapper.TRankingSnapshotMapper;
import com.dyc.ooc.mapper.TWindowMapper;
import com.dyc.ooc.util.SlotParser;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.WeekFields;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 商户评分快照任务（平台化一期第 1 步）
 * <p>
 * 口径（详见 docs/platform-phase1-handoff.md 第 1 步 + docs/sql/migrate_platform_phase1.sql 决策 1）：
 * <ul>
 *   <li>只统计有订单的评价，同一订单只取最新一条（TEvaluationMapper.selectAggByWindow）；</li>
 *   <li>贝叶斯平滑：bayes = (20*m + Σ rating*weight) / (20 + Σ weight)，无评价时 bayes = m；</li>
 *   <li>m = <b>今天之前最新一天</b>的全站均分，首日（无历史快照）用 3.0 冷启动。
 *       注意：不能取"当天已存在记录的平均"——当天的快照就是本任务写的，同一天重跑会把
 *       上一次结果算进 m，所有无评价档口的分数都会变，违反验收④「连跑两次值不变」；</li>
 *   <li>本步 final_score = bayes，准时率与投诉惩罚在第 3 步接入。</li>
 * </ul>
 * 幂等：按 (window_id, biz_date) upsert。单实例假设：本机只有一台后端；
 * 多实例部署需加分布式锁 / 分布式调度，否则会重复计算（值幂等，但浪费连接）。
 */
@Slf4j
@Component
public class ScoreRecalcTask {

    /** 贝叶斯先验权重：相当于先塞 20 条「全站均分」的虚拟评价 */
    private static final BigDecimal PRIOR_WEIGHT = BigDecimal.valueOf(20);

    /** 冷启动先验分（首日无历史快照） */
    private static final BigDecimal COLD_START_SCORE = new BigDecimal("3.0");

    @Autowired
    private TEvaluationMapper evaluationMapper;

    @Autowired
    private TWindowMapper windowMapper;

    @Autowired
    private TMerchantScoreMapper merchantScoreMapper;

    @Autowired
    private TOrderMapper orderMapper;

    @Autowired
    private TComplaintMapper complaintMapper;

    // ===== 第 3 步：最终分与惩罚参数（全部来自 application.yml，不硬编码） =====
    @Value("${app.score.final-bayes-weight:0.85}")
    private BigDecimal finalBayesWeight;

    @Value("${app.score.final-penalty-weight:0.15}")
    private BigDecimal finalPenaltyWeight;

    @Value("${app.score.complaint-penalty:0.2}")
    private BigDecimal complaintPenalty;

    @Value("${app.score.food-safety-penalty:0.5}")
    private BigDecimal foodSafetyPenalty;

    @Value("${app.score.penalty-max:1.0}")
    private BigDecimal penaltyMax;

    /**
     * 每天 03:10 重算当天快照（避开 03:00 的周榜单任务）。
     */
    @Scheduled(cron = "0 10 3 * * ?")
    public void recalcDaily() {
        int windows = recalcToday();
        log.info("评分快照定时任务完成, windows={}", windows);
    }

    /**
     * 重算当天所有营业档口的评分快照。
     * 独立成 public 方法，便于运维接口手动触发与验收复跑。
     *
     * @return 本次写入的档口数
     */
    public int recalcToday() {
        LocalDate today = LocalDate.now();
        BigDecimal siteMean = merchantScoreMapper.selectPriorMeanBefore(today);
        if (siteMean == null) {
            siteMean = COLD_START_SCORE;
            log.info("评分快照无历史先验，使用冷启动默认值 {}", COLD_START_SCORE);
        }

        List<TWindow> windows = windowMapper.selectList(
                new LambdaQueryWrapper<TWindow>().eq(TWindow::getStatus, 1));

        LocalDateTime since30d = LocalDateTime.now().minusDays(30);
        int written = 0;
        for (TWindow w : windows) {
            Map<String, Object> agg = evaluationMapper.selectAggByWindow(w.getId());
            long ratingCount = 0L;
            double weightSum = 0D;
            double weightedRatingSum = 0D;
            if (agg != null) {
                ratingCount = toNumber(agg.get("cnt")).longValue();
                weightSum = toNumber(agg.get("w_sum")).doubleValue();
                weightedRatingSum = toNumber(agg.get("w_rating_sum")).doubleValue();
            }

            BigDecimal bayes;
            if (ratingCount == 0 || weightSum <= 0) {
                bayes = siteMean;
            } else {
                BigDecimal numerator = PRIOR_WEIGHT.multiply(siteMean)
                        .add(BigDecimal.valueOf(weightedRatingSum));
                BigDecimal denominator = PRIOR_WEIGHT.add(BigDecimal.valueOf(weightSum));
                bayes = numerator.divide(denominator, 2, RoundingMode.HALF_UP);
            }

            // ===== 第 3 步：准时率 + 投诉惩罚 =====
            BigDecimal ontimeRate = calcOntimeRate(w.getId(), since30d);
            Map<String, Object> complaintStats = complaintMapper.selectValidStatsSince(w.getId(), since30d);
            int validComplaints = complaintStats == null
                    ? 0 : toNumber(complaintStats.get("validCnt")).intValue();
            int foodSafetyComplaints = complaintStats == null
                    ? 0 : toNumber(complaintStats.get("foodCnt")).intValue();

            // penalty = min(上限, 0.2*成立投诉数 + 0.5*食安成立数)
            BigDecimal penalty = complaintPenalty.multiply(BigDecimal.valueOf(validComplaints))
                    .add(foodSafetyPenalty.multiply(BigDecimal.valueOf(foodSafetyComplaints)));
            if (penalty.compareTo(penaltyMax) > 0) {
                penalty = penaltyMax;
            }
            penalty = penalty.setScale(3, RoundingMode.HALF_UP);

            // final = 0.85*bayes + 0.15*(5*(1-penalty))
            BigDecimal finalScore = finalBayesWeight.multiply(bayes)
                    .add(finalPenaltyWeight.multiply(
                            BigDecimal.valueOf(5).multiply(BigDecimal.ONE.subtract(penalty))))
                    .setScale(2, RoundingMode.HALF_UP);

            TMerchantScore score = new TMerchantScore();
            score.setWindowId(w.getId());
            score.setBizDate(today);
            score.setBayesScore(bayes);
            score.setFinalScore(finalScore);
            score.setRatingCount((int) ratingCount);
            score.setOntimeRate(ontimeRate);
            score.setPenalty(penalty);
            merchantScoreMapper.upsert(score);
            written++;
        }
        log.info("评分快照重算完成, date={}, windows={}, siteMean={}", today, written, siteMean);
        return written;
    }

    /**
     * 近 30 天准时率：只统计已取餐（status=3）、有实际取餐时间、且时段可解析的订单。
     * 时段不可解析 / 无样本时不计入；完全没有可统计样本时返回 null。
     */
    private BigDecimal calcOntimeRate(Long windowId, LocalDateTime since) {
        Date sinceDate = Date.from(since.atZone(ZoneId.systemDefault()).toInstant());
        List<TOrder> orders = orderMapper.selectList(
                new LambdaQueryWrapper<TOrder>()
                        .eq(TOrder::getWindowId, windowId)
                        .eq(TOrder::getStatus, 3)
                        .ge(TOrder::getCreateTime, sinceDate)
                        .isNotNull(TOrder::getPickupTime));
        int total = 0;
        int ontime = 0;
        for (TOrder order : orders) {
            if (order.getCreateTime() == null || order.getPickupTime() == null) {
                continue;
            }
            LocalDate bizDate = order.getCreateTime().toInstant()
                    .atZone(ZoneId.systemDefault()).toLocalDate();
            LocalDateTime slotEnd = SlotParser.parseEnd(order.getPickupTimeSlot(), bizDate);
            if (slotEnd == null) {
                continue;
            }
            LocalDateTime actualPickup = order.getPickupTime().toInstant()
                    .atZone(ZoneId.systemDefault()).toLocalDateTime();
            total++;
            if (!actualPickup.isAfter(slotEnd)) {
                ontime++;
            }
        }
        if (total == 0) {
            return null;
        }
        return BigDecimal.valueOf(ontime)
                .divide(BigDecimal.valueOf(total), 3, RoundingMode.HALF_UP);
    }

    private static Number toNumber(Object value) {
        return value instanceof Number ? (Number) value : 0;
    }

    // ==================== 第 2 步：周榜快照 ====================

    /** 每个榜最多收录的名次 */
    private static final int RANKING_SIZE = 10;

    @Autowired
    private TRankingSnapshotMapper rankingSnapshotMapper;

    /**
     * 每周一 03:00 生成周榜快照。
     * 排在每日 03:10 重算之前，所以取的是「最近一天」的快照（通常是周日），
     * 见 TMerchantScoreMapper.selectMaxBizDateOnOrBefore。
     */
    @Scheduled(cron = "0 0 3 ? * MON")
    @Transactional
    public void buildWeeklyRankingScheduled() {
        int rows = doBuildWeeklyRanking(LocalDate.now());
        log.info("周榜快照定时任务完成, rows={}", rows);
    }

    /**
     * 按指定日期生成周榜快照（供运维 / 验收换周复跑）。
     * 独立 public + @Transactional：Controller 调用会走代理，事务生效。
     */
    @Transactional
    public int buildWeeklyRanking(LocalDate date) {
        return doBuildWeeklyRanking(date);
    }

    private int doBuildWeeklyRanking(LocalDate date) {
        String periodKey = isoPeriodKey(date);
        LocalDate snapshotDate = merchantScoreMapper.selectMaxBizDateOnOrBefore(date);
        if (snapshotDate == null) {
            log.warn("周榜跳过：{} 之前没有任何评分快照", date);
            return 0;
        }

        // 排序口径固定：分数降序 → 评价条数降序 → windowId 升序（保证同分可复现）
        List<TMerchantScore> scores = merchantScoreMapper.selectList(
                new LambdaQueryWrapper<TMerchantScore>()
                        .eq(TMerchantScore::getBizDate, snapshotDate)
                        .orderByDesc(TMerchantScore::getFinalScore)
                        .orderByDesc(TMerchantScore::getRatingCount)
                        .orderByAsc(TMerchantScore::getWindowId));

        List<TWindow> windows = windowMapper.selectList(null);
        Map<Long, TWindow> windowById = new HashMap<>();
        for (TWindow w : windows) {
            windowById.put(w.getId(), w);
        }

        // 全站榜
        int rows = saveRanking(periodKey, "global", 0L, topN(scores, RANKING_SIZE));

        // 食堂榜：按窗口所属食堂分组，每组前 10
        Map<Long, List<TMerchantScore>> byCanteen = new HashMap<>();
        for (TMerchantScore s : scores) {
            TWindow w = windowById.get(s.getWindowId());
            if (w == null || w.getCanteenId() == null) {
                continue;
            }
            byCanteen.computeIfAbsent(w.getCanteenId(), k -> new ArrayList<>()).add(s);
        }
        for (Map.Entry<Long, List<TMerchantScore>> e : byCanteen.entrySet()) {
            rows += saveRanking(periodKey, "canteen", e.getKey(), topN(e.getValue(), RANKING_SIZE));
        }

        log.info("周榜快照完成, periodKey={}, snapshotDate={}, canteenCount={}, rows={}",
                periodKey, snapshotDate, byCanteen.size(), rows);
        return rows;
    }

    /**
     * 先删后插保证同一周期重复执行结果一致；表上的唯一键再兜一层。
     */
    private int saveRanking(String periodKey, String scope, Long scopeId, List<TMerchantScore> list) {
        rankingSnapshotMapper.deletePeriodScope(periodKey, scope, scopeId);
        int rank = 1;
        for (TMerchantScore s : list) {
            TRankingSnapshot snapshot = new TRankingSnapshot();
            snapshot.setPeriodKey(periodKey);
            snapshot.setScope(scope);
            snapshot.setScopeId(scopeId);
            snapshot.setWindowId(s.getWindowId());
            snapshot.setRankNo(rank++);
            snapshot.setScore(s.getFinalScore());
            rankingSnapshotMapper.insert(snapshot);
        }
        return list.size();
    }

    private static List<TMerchantScore> topN(List<TMerchantScore> list, int n) {
        return list.size() <= n ? list : list.subList(0, n);
    }

    /**
     * ISO 周键，如 2026-W51。用 weekBasedYear 而不是普通年份，
     * 避免跨年周（12/31、01/01）出现 "2027-W01" 与 "2026-W53" 不一致。
     */
    public static String isoPeriodKey(LocalDate date) {
        WeekFields wf = WeekFields.ISO;
        int week = date.get(wf.weekOfWeekBasedYear());
        int weekYear = date.get(wf.weekBasedYear());
        return String.format("%d-W%02d", weekYear, week);
    }

    /**
     * 从 periodKey 解析 ISO 周序号，供展示轮换使用；格式非法时退回第 1 周。
     */
    public static int weekIndexOf(String periodKey) {
        if (periodKey == null) {
            return 1;
        }
        int idx = periodKey.indexOf('W');
        if (idx < 0 || idx + 1 >= periodKey.length()) {
            return 1;
        }
        try {
            return Integer.parseInt(periodKey.substring(idx + 1));
        } catch (NumberFormatException e) {
            return 1;
        }
    }
}