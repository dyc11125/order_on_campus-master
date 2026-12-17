package com.dyc.ooc.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.dyc.ooc.domain.pojo.TMerchantScore;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * 商户评分快照 Mapper
 */
@Mapper
public interface TMerchantScoreMapper extends BaseMapper<TMerchantScore> {

    /**
     * 按 (window_id, biz_date) 幂等写入。唯一键冲突时整行覆盖计算字段。
     */
    @Insert("""
            INSERT INTO t_merchant_score
              (window_id, biz_date, bayes_score, final_score, rating_count, ontime_rate, penalty, calc_time)
            VALUES
              (#{windowId}, #{bizDate}, #{bayesScore}, #{finalScore}, #{ratingCount}, #{ontimeRate}, #{penalty}, NOW())
            ON DUPLICATE KEY UPDATE
              bayes_score  = VALUES(bayes_score),
              final_score  = VALUES(final_score),
              rating_count = VALUES(rating_count),
              ontime_rate  = VALUES(ontime_rate),
              penalty      = VALUES(penalty),
              calc_time    = NOW()
            """)
    int upsert(TMerchantScore score);

    /**
     * 取「今天之前最新一天」的全站平均分，作为贝叶斯先验 m。
     * <p>
     * 不能取"当天已存在记录的平均"：当天的快照就是本任务自己写的，
     * 同一天第二次重跑会把第一次的结果算进 m，所有无评价档口的分数都会变，
     * 与验收④"连跑两次值不变"冲突。取前一天则同一天内 m 恒定。
     */
    @Select("""
            SELECT AVG(final_score) FROM t_merchant_score
            WHERE biz_date = (SELECT MAX(biz_date) FROM t_merchant_score WHERE biz_date < #{today})
            """)
    BigDecimal selectPriorMeanBefore(@Param("today") LocalDate today);

    /**
     * 取不晚于指定日期的最近一个快照日期。
     * <p>
     * 周榜任务排在每日 03:10 重算之前（周一 03:00），当天还没有快照，
     * 必须回退到最近一天（周日）。没有历史快照时返回 null。
     */
    @Select("SELECT MAX(biz_date) FROM t_merchant_score WHERE biz_date <= #{date}")
    LocalDate selectMaxBizDateOnOrBefore(@Param("date") LocalDate date);

    /**
     * 取最新一天的全部快照，供 /windows/all 批量回填（避免循环查库）。
     * 返回 keys：windowId / finalScore / ratingCount。
     */
    @Select("""
            SELECT s.window_id AS windowId, s.final_score AS finalScore, s.rating_count AS ratingCount
            FROM t_merchant_score s
            JOIN (SELECT MAX(biz_date) AS max_date FROM t_merchant_score) m ON s.biz_date = m.max_date
            """)
    List<Map<String, Object>> selectLatestSnapshots();
}