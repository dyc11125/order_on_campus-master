package com.dyc.ooc.controller;

import cn.dev33.satoken.annotation.SaCheckRole;
import cn.dev33.satoken.util.SaResult;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dyc.ooc.domain.pojo.TCanteen;
import com.dyc.ooc.domain.pojo.TRankingSnapshot;
import com.dyc.ooc.domain.pojo.TWindow;
import com.dyc.ooc.mapper.TRankingSnapshotMapper;
import com.dyc.ooc.service.TCanteenService;
import com.dyc.ooc.service.TWindowService;
import com.dyc.ooc.task.ScoreRecalcTask;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 周榜查询 / 手动重建
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/rankings")
@Tag(name = "榜单", description = "周榜快照查询与重建")
public class RankingController {

    @Autowired
    private TRankingSnapshotMapper rankingSnapshotMapper;

    @Autowired
    private TWindowService windowService;

    @Autowired
    private TCanteenService canteenService;

    @Autowired
    private ScoreRecalcTask scoreRecalcTask;

    /**
     * 榜单查询。游客可读（SaTokenConfig 对 GET /api/v1/rankings 放行）。
     * <ul>
     *   <li>periodKey 不传取本周；查不到返回空数组，不报错（新一周首次生成前是正常状态）；</li>
     *   <li>rankNo 是真实名次；displayOrder 是展示位置（前 3 固定，4–10 按周轮换）；</li>
     *   <li>只查快照表，不触发任何聚合计算。</li>
     * </ul>
     */
    @GetMapping
    @Operation(summary = "榜单查询", description = "按周查询快照；periodKey 不传取本周；无数据返回空数组")
    public SaResult list(@RequestParam(value = "scope", required = false, defaultValue = "global") String scope,
                         @RequestParam(value = "canteenId", required = false) Long canteenId,
                         @RequestParam(value = "periodKey", required = false) String periodKey) {
        if (!"global".equals(scope) && !"canteen".equals(scope)) {
            return SaResult.error("scope 仅支持 global / canteen");
        }
        if ("canteen".equals(scope) && canteenId == null) {
            return SaResult.error("scope=canteen 时 canteenId 不能为空");
        }

        String pk = (periodKey == null || periodKey.isBlank())
                ? ScoreRecalcTask.isoPeriodKey(LocalDate.now())
                : periodKey;
        Long scopeId = "global".equals(scope) ? 0L : canteenId;

        List<TRankingSnapshot> snapshots = rankingSnapshotMapper.selectList(
                new LambdaQueryWrapper<TRankingSnapshot>()
                        .eq(TRankingSnapshot::getPeriodKey, pk)
                        .eq(TRankingSnapshot::getScope, scope)
                        .eq(TRankingSnapshot::getScopeId, scopeId)
                        .orderByAsc(TRankingSnapshot::getRankNo));
        if (snapshots.isEmpty()) {
            return SaResult.data(Collections.emptyList());
        }

        Set<Long> windowIds = snapshots.stream()
                .map(TRankingSnapshot::getWindowId)
                .collect(Collectors.toSet());
        Map<Long, TWindow> windowById = windowService.listByIds(windowIds).stream()
                .collect(Collectors.toMap(TWindow::getId, w -> w));
        Set<Long> canteenIds = windowById.values().stream()
                .map(TWindow::getCanteenId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, TCanteen> canteenById = canteenIds.isEmpty()
                ? Collections.emptyMap()
                : canteenService.listByIds(canteenIds).stream()
                        .collect(Collectors.toMap(TCanteen::getId, c -> c));

        int weekIndex = ScoreRecalcTask.weekIndexOf(pk);
        List<Map<String, Object>> result = new ArrayList<>();
        for (TRankingSnapshot s : snapshots) {
            TWindow w = windowById.get(s.getWindowId());
            int rankNo = s.getRankNo();
            // 轮换规则：前 3 名原序；第 4–10 名在 4..10 内按周序号循环平移。
            // 库里永远存真实名次 rank_no，展示顺序只在这里算，历史快照可复原。
            int displayOrder = rankNo <= 3
                    ? rankNo
                    : 4 + Math.floorMod(rankNo - 4 + weekIndex, 7);

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("windowId", s.getWindowId());
            item.put("windowName", w == null ? null : w.getName());
            TCanteen c = (w == null || w.getCanteenId() == null) ? null : canteenById.get(w.getCanteenId());
            item.put("canteenName", c == null ? null : c.getName());
            item.put("rankNo", rankNo);
            item.put("displayOrder", displayOrder);
            item.put("score", s.getScore());
            result.add(item);
        }
        // 按展示位置返回，前端按顺序渲染即可
        result.sort(Comparator.comparingInt(m -> (Integer) m.get("displayOrder")));
        return SaResult.data(result);
    }

    /**
     * 手动重建周榜快照（系统管理员）。定时任务每周一 03:00 已跑；
     * 此接口用于运维补跑与验收换周复跑。
     */
    @PostMapping("/rebuild")
    @SaCheckRole("system_admin")
    @Operation(summary = "手动重建周榜快照", description = "按指定日期（默认今天）重建；供运维/验收换周复跑")
    public SaResult rebuild(@RequestParam(value = "date", required = false) String date) {
        LocalDate d = (date == null || date.isBlank()) ? LocalDate.now() : LocalDate.parse(date);
        int rows = scoreRecalcTask.buildWeeklyRanking(d);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("periodKey", ScoreRecalcTask.isoPeriodKey(d));
        data.put("date", d.toString());
        data.put("rows", rows);
        return SaResult.data(data);
    }
}