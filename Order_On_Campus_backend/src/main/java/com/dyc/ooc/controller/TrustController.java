package com.dyc.ooc.controller;

import cn.dev33.satoken.util.SaResult;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dyc.ooc.domain.pojo.TComplaint;
import com.dyc.ooc.domain.pojo.TMerchantLicense;
import com.dyc.ooc.domain.pojo.TMerchantScore;
import com.dyc.ooc.domain.pojo.TWindow;
import com.dyc.ooc.mapper.TComplaintMapper;
import com.dyc.ooc.mapper.TMerchantLicenseMapper;
import com.dyc.ooc.mapper.TMerchantScoreMapper;
import com.dyc.ooc.service.TWindowService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 档口信任卡：评分 + 准时率 + 投诉 + 资质。
 * <p>
 * 缺数据一律返回 null，不返回 0——「0 次投诉」和「没有投诉数据」是两件事。
 * 注：项目全局 Jackson 配置为 non_null，null 字段在 JSON 里表现为字段缺失，
 * 前端按 undefined / null 同样处理即可。
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/windows")
@Tag(name = "信任卡", description = "档口信任卡")
public class TrustController {

    @Autowired
    private TWindowService windowService;

    @Autowired
    private TMerchantScoreMapper merchantScoreMapper;

    @Autowired
    private TComplaintMapper complaintMapper;

    @Autowired
    private TMerchantLicenseMapper merchantLicenseMapper;

    /**
     * 信任卡。游客可读（GET /api/v1/windows/** 已在 SaTokenConfig 放行）。
     */
    @GetMapping("/{id}/trust")
    @Operation(summary = "档口信任卡", description = "评分、准时率、近30天成立投诉、平均处理时长与资质；缺数据为 null（全局 non_null，JSON 中表现为字段缺失）")
    public SaResult trust(@PathVariable("id") Long id) {
        TWindow window = windowService.getById(id);
        if (window == null) {
            return SaResult.error("窗口不存在");
        }

        TMerchantScore latest = merchantScoreMapper.selectOne(
                new LambdaQueryWrapper<TMerchantScore>()
                        .eq(TMerchantScore::getWindowId, id)
                        .orderByDesc(TMerchantScore::getBizDate)
                        .last("LIMIT 1"));

        LocalDateTime since = LocalDateTime.now().minusDays(30);

        // 该窗口从来没有投诉记录 → complaints30d = null（而不是 0）；
        // 有过记录但近 30 天没有成立 → 0。
        long totalComplaints = complaintMapper.selectCount(
                new LambdaQueryWrapper<TComplaint>().eq(TComplaint::getWindowId, id));
        Integer complaints30d = null;
        if (totalComplaints > 0) {
            Map<String, Object> stats = complaintMapper.selectValidStatsSince(id, since);
            complaints30d = toInt(stats == null ? null : stats.get("validCnt"));
        }

        Double avgHandle = complaintMapper.selectAvgHandleHoursSince(id, since);
        BigDecimal avgHandleHours = avgHandle == null
                ? null
                : BigDecimal.valueOf(avgHandle).setScale(1, RoundingMode.HALF_UP);

        TMerchantLicense license = merchantLicenseMapper.selectOne(
                new LambdaQueryWrapper<TMerchantLicense>()
                        .eq(TMerchantLicense::getWindowId, id)
                        .orderByDesc(TMerchantLicense::getId)
                        .last("LIMIT 1"));

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("score", latest == null ? null : latest.getFinalScore());
        data.put("ratingCount", latest == null ? null : latest.getRatingCount());
        data.put("ontimeRate", latest == null ? null : latest.getOntimeRate());
        data.put("complaints30d", complaints30d);
        data.put("avgHandleHours", avgHandleHours);
        if (license == null) {
            data.put("license", null);
        } else {
            Map<String, Object> l = new LinkedHashMap<>();
            l.put("no", license.getLicenseNo());
            l.put("expireDate", license.getExpireDate() == null ? null : license.getExpireDate().toString());
            l.put("verified", license.getVerified() != null && license.getVerified() == 1);
            data.put("license", l);
        }
        return SaResult.data(data);
    }

    private static int toInt(Object value) {
        return value instanceof Number ? ((Number) value).intValue() : 0;
    }
}