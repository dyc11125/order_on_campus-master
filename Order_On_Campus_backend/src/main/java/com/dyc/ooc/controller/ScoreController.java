package com.dyc.ooc.controller;

import cn.dev33.satoken.annotation.SaCheckRole;
import cn.dev33.satoken.util.SaResult;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dyc.ooc.domain.pojo.TMerchantScore;
import com.dyc.ooc.mapper.TMerchantScoreMapper;
import com.dyc.ooc.task.ScoreRecalcTask;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 档口评分卡 / 手动重算
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/windows")
@Tag(name = "档口评分", description = "档口评分卡与手动重算")
public class ScoreController {

    @Autowired
    private TMerchantScoreMapper merchantScoreMapper;

    @Autowired
    private ScoreRecalcTask scoreRecalcTask;

    /**
     * 档口评分卡：最新分数 + 近 30 天趋势。游客可读（SaTokenConfig 对 GET /api/v1/windows/** 放行）。
     */
    @GetMapping("/{id}/score")
    @Operation(summary = "档口评分卡", description = "返回最新评分、贝叶斯分、评价条数与近30天趋势；无快照时只返回空 trend")
    public SaResult getScore(@PathVariable("id") Long id) {
        TMerchantScore latest = merchantScoreMapper.selectOne(
                new LambdaQueryWrapper<TMerchantScore>()
                        .eq(TMerchantScore::getWindowId, id)
                        .orderByDesc(TMerchantScore::getBizDate)
                        .last("LIMIT 1"));

        List<TMerchantScore> recent = merchantScoreMapper.selectList(
                new LambdaQueryWrapper<TMerchantScore>()
                        .eq(TMerchantScore::getWindowId, id)
                        .ge(TMerchantScore::getBizDate, LocalDate.now().minusDays(30))
                        .orderByAsc(TMerchantScore::getBizDate));

        List<Map<String, Object>> trend = recent.stream().map(s -> {
            Map<String, Object> point = new LinkedHashMap<>();
            point.put("date", s.getBizDate() == null ? null : s.getBizDate().toString());
            point.put("score", s.getFinalScore());
            return point;
        }).collect(Collectors.toList());

        Map<String, Object> data = new LinkedHashMap<>();
        if (latest != null) {
            data.put("score", latest.getFinalScore());
            data.put("bayesScore", latest.getBayesScore());
            data.put("ratingCount", latest.getRatingCount());
        }
        // 无数据也返回空数组，不返回 null（前端直接 v-for）
        data.put("trend", trend);
        return SaResult.data(data);
    }

    /**
     * 手动重算今日评分快照（系统管理员）。
     * 定时任务每日 03:10 已跑；此接口用于运维/演示与验收复跑。
     */
    @PostMapping("/scores/recalc")
    @SaCheckRole("system_admin")
    @Operation(summary = "手动重算今日评分快照", description = "仅供运维/演示；每日 03:10 已有定时任务")
    public SaResult recalc() {
        int windows = scoreRecalcTask.recalcToday();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("date", LocalDate.now().toString());
        data.put("windows", windows);
        return SaResult.data(data);
    }
}