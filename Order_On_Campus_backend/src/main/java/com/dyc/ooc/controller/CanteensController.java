package com.dyc.ooc.controller;

import cn.dev33.satoken.annotation.SaCheckRole;
import cn.dev33.satoken.util.SaResult;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dyc.ooc.domain.pojo.TCanteen;
import com.dyc.ooc.service.TCanteenService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;


/**
 * 食堂处理器
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/canteens")
@Tag(name = "食堂管理", description = "食堂相关接口")
public class CanteensController {

    @Autowired
    private TCanteenService tCanteenService;

    /**
     * 获取食堂列表
     */
    @GetMapping
    @Operation(summary = "获取食堂列表", description = "支持按状态筛选，默认返回所有；分页默认第1页10条")
    public SaResult getCanteens(
            @RequestParam(value = "status", required = false) Integer status,
            @RequestParam(value = "page", defaultValue = "1") Integer current,
            @RequestParam(value = "size", defaultValue = "10") Integer size) {
        log.info("获取食堂列表, status={}, page={}/{}", status, current, size);
        Page<TCanteen> tCanteens = tCanteenService.getCanteensStatusIsTrue(status, current, size);
        return SaResult.data(tCanteens);
    }

    /**
     * 查询全部食堂列表（不分页，用于下拉选择器）
     */
    @GetMapping("/all")
    @Operation(summary = "查询全部食堂", description = "返回所有食堂的平铺列表，适合下拉选择器使用")
    public SaResult getAllCanteens() {
        log.info("查询全部食堂列表");
        java.util.List<TCanteen> list = tCanteenService.list();
        return SaResult.data(list);
    }

    /**
     * 根据id查询食堂信息
     */
    @GetMapping("/{id}")
    @Operation(summary = "根据id查询食堂信息")
    public SaResult getCanteenById(@PathVariable("id") Long id) {
        log.info("根据id查询食堂信息{}", id);
        TCanteen tCanteen = tCanteenService.getById(id);
        if (tCanteen == null) {
            return SaResult.error("查询失败");
        }
        return SaResult.data(tCanteen);
    }

    /**
     * 新增食堂
     */
    @PostMapping
    @Operation(summary = "新增食堂")
    @SaCheckRole("system_admin")
    public SaResult createCanteen(@RequestBody TCanteen tCanteen) {
        log.info("新增食堂{}", tCanteen);
        return tCanteenService.save(tCanteen) ? SaResult.ok("新增成功！") : SaResult.error("新增失败！");
    }

    /**
     * 更新食堂信息
     */
    @PutMapping("/{id}")
    @Operation(summary = "更新食堂信息")
    @SaCheckRole("system_admin")
    public SaResult updateCanteen(@PathVariable("id") Long id, @RequestBody TCanteen tCanteen) {
        log.info("更新食堂信息, id={}, data={}", id, tCanteen);
        tCanteen.setId(id);
        tCanteen.setUpdateTime(LocalDateTime.now());
        return tCanteenService.updateByIdd(tCanteen) ? SaResult.ok("更新成功！") : SaResult.error("更新失败！");
    }

    /**
     * 根据id删除食堂信息
     */
    @DeleteMapping("/{id}")
    @Operation(summary = "根据id删除食堂信息")
    @SaCheckRole("system_admin")
    public SaResult deleteCanteenById(@PathVariable("id") Long id) {
        log.info("根据id删除食堂信息{}", id);
        return tCanteenService.removeById(id) ? SaResult.ok("删除成功！") : SaResult.error("删除失败！");
    }

    /**
     * 分配食堂管理员
     */
    @PutMapping("/{id}/assign-admin")
    @Operation(summary = "分配食堂管理员", description = "系统管理员给食堂分配管理员")
    @SaCheckRole("system_admin")
    public SaResult assignAdmin(@PathVariable Long id, @RequestBody java.util.Map<String, Long> body) {
        Long adminId = body.get("adminId");
        if (adminId == null) return SaResult.error("管理员ID不能为空");
        TCanteen canteen = tCanteenService.getById(id);
        if (canteen == null) return SaResult.error("食堂不存在");
        // 先清除旧的（如果该管理员之前管理别的食堂）
        com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<TCanteen> clearWrapper =
            new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<>();
        clearWrapper.eq(TCanteen::getAdminId, adminId).set(TCanteen::getAdminId, null);
        tCanteenService.update(clearWrapper);
        // 分配新的
        canteen.setAdminId(adminId);
        canteen.setUpdateTime(LocalDateTime.now());
        tCanteenService.updateByIdd(canteen);
        log.info("食堂{}分配管理员{}", id, adminId);
        return SaResult.ok("分配成功");
    }
}
