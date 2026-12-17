package com.dyc.ooc.controller;

import cn.dev33.satoken.annotation.SaCheckRole;
import cn.dev33.satoken.annotation.SaMode;
import cn.dev33.satoken.stp.StpUtil;
import cn.dev33.satoken.util.SaResult;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dyc.ooc.domain.pojo.TCanteen;
import com.dyc.ooc.domain.pojo.TWindow;
import com.dyc.ooc.service.PrepSuggestionService;
import com.dyc.ooc.service.TCanteenService;
import com.dyc.ooc.service.TWindowService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 备餐建议助手
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/prep")
@Tag(name = "备餐建议", description = "按历史分位数给建议量，模型失败可降级")
public class PrepController {

    @Autowired
    private PrepSuggestionService prepSuggestionService;

    @Autowired
    private TWindowService windowService;

    @Autowired
    private TCanteenService canteenService;

    /**
     * 备餐建议。商户只能查本食堂窗口，平台可查全部。
     */
    @GetMapping("/suggestion")
    @SaCheckRole(value = {"canteen_admin", "system_admin"}, mode = SaMode.OR)
    @Operation(summary = "备餐建议", description = "返回 p50/p90/建议量与模型建议；样本不足或模型失败时降级")
    public SaResult suggestion(@RequestParam("windowId") Long windowId,
                               @RequestParam(value = "date", required = false) String date) {
        TWindow window = windowService.getById(windowId);
        if (window == null) {
            return SaResult.error("窗口不存在");
        }
        if (!StpUtil.hasRole("system_admin")
                && !managedWindowIds(StpUtil.getLoginIdAsLong()).contains(windowId)) {
            return SaResult.error("无权查看该窗口").setCode(403);
        }

        LocalDate day;
        try {
            day = (date == null || date.isBlank()) ? LocalDate.now() : LocalDate.parse(date);
        } catch (DateTimeParseException e) {
            return SaResult.error("date 格式应为 yyyy-MM-dd");
        }
        return SaResult.data(prepSuggestionService.suggest(windowId, day));
    }

    /**
     * 当前管理员能管的窗口：直接分配给该管理员的窗口 + 其管理的食堂下的所有窗口。
     */
    private Set<Long> managedWindowIds(Long userId) {
        Set<Long> canteenIds = canteenService.list(
                        new LambdaQueryWrapper<TCanteen>().eq(TCanteen::getAdminId, userId))
                .stream()
                .map(TCanteen::getId)
                .collect(Collectors.toSet());

        LambdaQueryWrapper<TWindow> wrapper = new LambdaQueryWrapper<>();
        if (canteenIds.isEmpty()) {
            wrapper.eq(TWindow::getAdminId, userId);
        } else {
            wrapper.eq(TWindow::getAdminId, userId)
                    .or()
                    .in(TWindow::getCanteenId, canteenIds);
        }
        return windowService.list(wrapper).stream()
                .map(TWindow::getId)
                .collect(Collectors.toSet());
    }
}