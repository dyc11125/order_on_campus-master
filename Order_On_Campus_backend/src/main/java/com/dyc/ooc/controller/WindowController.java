package com.dyc.ooc.controller;

import cn.dev33.satoken.annotation.SaCheckRole;
import cn.dev33.satoken.stp.StpUtil;
import cn.dev33.satoken.util.SaResult;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dyc.ooc.domain.pojo.TCanteen;
import com.dyc.ooc.domain.pojo.TUser;
import com.dyc.ooc.domain.pojo.TWindow;
import com.dyc.ooc.mapper.TMerchantScoreMapper;
import com.dyc.ooc.service.TCanteenService;
import com.dyc.ooc.service.TUserService;
import com.dyc.ooc.service.TWindowService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/v1/windows")
@Tag(name="窗口管理",description = "窗口管理相关接口")
public class WindowController {
    @Autowired
    private TWindowService windowService;

    @Autowired
    private TCanteenService tCanteenService;

    @Autowired
    private TUserService tUserService;

    @Autowired
    private TMerchantScoreMapper merchantScoreMapper;

    /**
     * 获取当前管理员管理的窗口列表
     * 根据当前登录的食堂管理员，查出其管理的食堂的所有窗口
     */
    @GetMapping("/my")
    @Operation(summary = "获取当前管理员管理的窗口列表")
    public SaResult getMyWindows() {
        long userId = StpUtil.getLoginIdAsLong();
        log.info("获取当前管理员 {} 管理的窗口列表", userId);

        // 查找管理员管理的食堂
        LambdaQueryWrapper<TCanteen> canteenWrapper = new LambdaQueryWrapper<>();
        canteenWrapper.eq(TCanteen::getAdminId, userId);
        TCanteen canteen = tCanteenService.getOne(canteenWrapper);

        if (canteen == null) {
            // 后备：查找直接分配给该管理员的窗口
            LambdaQueryWrapper<TWindow> winFallback = new LambdaQueryWrapper<>();
            winFallback.eq(TWindow::getAdminId, userId);
            List<TWindow> fallbackList = windowService.list(winFallback);
            fallbackList.forEach(w -> { w.setCreateTime(null); w.setUpdateTime(null); });
            List<Map<String, Object>> result = new ArrayList<>();
            for (TWindow w : fallbackList) {
                Map<String, Object> m = new HashMap<>();
                m.put("id", w.getId());
                m.put("name", w.getName());
                m.put("canteenId", w.getCanteenId());
                result.add(m);
            }
            return SaResult.data(result);
        }

        // 查该食堂下的所有窗口
        LambdaQueryWrapper<TWindow> winWrapper = new LambdaQueryWrapper<>();
        winWrapper.eq(TWindow::getCanteenId, canteen.getId());
        List<TWindow> windows = windowService.list(winWrapper);

        List<Map<String, Object>> result = new ArrayList<>();
        for (TWindow w : windows) {
            Map<String, Object> m = new HashMap<>();
            m.put("id", w.getId());
            m.put("name", w.getName());
            m.put("canteenId", w.getCanteenId());
            result.add(m);
        }
        return SaResult.data(result);
    }

    /**
     * 新增窗口
     * @param tWindow
     * @return
     */
    @PostMapping
    @Operation(summary = "新增窗口")
    @SaCheckRole("system_admin")
    public SaResult addWindow(@RequestBody TWindow tWindow) {
        log.info("新增窗口");
        int result = windowService.addWindowInfo(tWindow);
        return result > 0 ? SaResult.ok("添加成功！") : SaResult.error("添加失败！");
    }

    /**
     * 查询窗口列表
     * @param canteenId 食堂ID（必填）
     * @param status 营业状态筛选（可选）
     * @return
     */
    @GetMapping("/all")
    @Operation(summary = "查询窗口列表")
    public SaResult getWindowInfo(@RequestParam(value = "canteenId",required = false) Long canteenId,
                                   @RequestParam(value = "status", required = false) Integer status) {
        log.info("查询窗口, canteenId={}, status={}", canteenId, status);
        java.util.List<TWindow> list = windowService.listById(canteenId);
        // 按状态筛选
        if (status != null) {
            list = list.stream().filter(w -> status.equals(w.getStatus())).collect(java.util.stream.Collectors.toList());
        }
        // 列表展示字段：管理员姓名——窗口单独分配过管理员则显示该管理员；
        // 否则回退显示所属食堂的管理员（食堂分配后窗口管理页自动跟随更新）
        for (TWindow w : list) {
            TUser admin = w.getAdminId() != null ? tUserService.getById(w.getAdminId()) : null;
            if (admin == null && w.getCanteenId() != null) {
                TCanteen canteen = tCanteenService.getById(w.getCanteenId());
                if (canteen != null && canteen.getAdminId() != null) {
                    admin = tUserService.getById(canteen.getAdminId());
                }
            }
            w.setAdminName(admin != null && admin.getRealName() != null && !admin.getRealName().isEmpty()
                    ? admin.getRealName() : admin != null ? admin.getUsername() : null);
        }
        // 列表展示字段：评分——一次性取「最新一天」的快照批量回填，
        // 不在循环里逐条查库（见 docs/sql/migrate_platform_phase1.sql 决策 1 与第 1 步 3.4）
        List<Map<String, Object>> snapshotRows = merchantScoreMapper.selectLatestSnapshots();
        Map<Long, Map<String, Object>> snapshotByWindow = new HashMap<>();
        for (Map<String, Object> row : snapshotRows) {
            Object wid = row.get("windowId");
            if (wid instanceof Number) {
                snapshotByWindow.put(((Number) wid).longValue(), row);
            }
        }
        for (TWindow w : list) {
            Map<String, Object> row = snapshotByWindow.get(w.getId());
            if (row == null) {
                continue;
            }
            Object finalScore = row.get("finalScore");
            if (finalScore != null) {
                w.setScore(new BigDecimal(finalScore.toString()));
            }
            Object ratingCount = row.get("ratingCount");
            if (ratingCount instanceof Number) {
                w.setRatingCount(((Number) ratingCount).intValue());
            }
        }
        return SaResult.data(list);
    }

    /**
     * 分配窗口管理员账号
     * @param id 窗口ID（路径参数）
     * @return
     */
    @PutMapping("/{id}/assign-admin")
    @Operation(summary = "分配窗口管理员账号", description = "将指定管理员账号分配到窗口")
    @SaCheckRole("system_admin")
    public SaResult assignAdmin(@PathVariable("id") Long id,
                                @RequestParam("adminId") Long adminId) {
        log.info("分配窗口管理员, windowId={}, adminId={}", id, adminId);
        if (id == null) {
            return SaResult.error("窗口ID不能为空");
        }
        if (adminId == null) {
            return SaResult.error("管理员ID不能为空");
        }
        int result = windowService.assignAdmin(id, adminId);
        return result > 0 ? SaResult.ok("分配成功！") : SaResult.error("分配失败！");
    }

    /**
     * 修改窗口信息
     * @param tWindow
     * @return
     */
    @PutMapping("/{id}")
    @Operation(summary = "修改窗口信息")
    @SaCheckRole("system_admin")
    public SaResult updateWindowInfo(@PathVariable("id") Long id, @RequestBody TWindow tWindow) {
        log.info("修改窗口信息, id={}", id);
        tWindow.setId(id);
        tWindow.setUpdateTime(LocalDateTime.now());
        boolean updateById = windowService.updateById(tWindow);
        return updateById ? SaResult.ok("更新成功！！") : SaResult.error("更新失败！");
    }

    /**
     * 删除窗口
     * @param id
     * @return
     */
    @DeleteMapping("/{id}")
    @Operation(summary = "删除窗口")
    @SaCheckRole("system_admin")
    public SaResult deleteWindowInfo(@PathVariable("id") Long id) {
        log.info("删除窗口");
        boolean removeById = windowService.removeById(id);
        return removeById ? SaResult.ok("删除成功！") : SaResult.error("删除失败！");
    }


}
