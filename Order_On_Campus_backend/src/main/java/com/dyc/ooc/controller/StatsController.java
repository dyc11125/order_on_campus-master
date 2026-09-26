package com.dyc.ooc.controller;

import cn.dev33.satoken.annotation.SaCheckRole;
import cn.dev33.satoken.util.SaResult;
import com.dyc.ooc.domain.vo.OverviewStatsVO;
import com.dyc.ooc.domain.vo.WindowStatsVO;
import com.dyc.ooc.service.StatsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

@RestController
@Slf4j
@RequestMapping("/api/v1/stats")
@Tag(name = "数据统计", description = "窗口统计、全局统计等数据报表接口")
public class StatsController {

    @Autowired
    private StatsService statsService;

    /**
     * 10.1 食堂管理员统计
     */
    @GetMapping("/window/{windowId}")
    @Operation(summary = "窗口数据统计", description = "获取指定窗口的今日订单、营业额、热销菜品、时段分布、近7天趋势")
    @SaCheckRole({"canteen_admin", "system_admin"})
    public SaResult windowStats(@PathVariable Long windowId,
                                 @RequestParam(required = false) String date) {
        WindowStatsVO result = statsService.getWindowStats(windowId, date);
        return SaResult.data(result);
    }

    /**
     * 10.2 系统管理员全局统计
     */
    @GetMapping("/overview")
    @Operation(summary = "全局数据统计", description = "获取全校总用户、食堂、订单数，窗口评分排行，近30天订单趋势")
    @SaCheckRole("system_admin")
    public SaResult overview() {
        OverviewStatsVO result = statsService.getOverviewStats();
        return SaResult.data(result);
    }

}
