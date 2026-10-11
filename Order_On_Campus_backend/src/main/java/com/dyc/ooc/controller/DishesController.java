package com.dyc.ooc.controller;

import cn.dev33.satoken.annotation.SaCheckRole;
import cn.dev33.satoken.annotation.SaMode;
import cn.dev33.satoken.util.SaResult;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dyc.ooc.domain.pojo.TDish;
import com.dyc.ooc.service.TDishService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;

@Slf4j
@RestController
@Tag(name = "菜品管理",description = "菜品管理的相关接口")
@RequestMapping("/api/v1/dishes")
public class DishesController {
    @Autowired
    private TDishService dishService;

    /**
     * 查询菜品列表（分页 + 筛选）
     * 支持 windowId
     * 支持 status、category 筛选
     */
    @GetMapping
    @Operation(summary = "分页查询菜品列表", description = "支持按窗口/食堂筛选，支持状态、分类筛选")
    public SaResult getDishes(@RequestParam(value = "windowId", required = false) Integer windowId,
                              @RequestParam(value = "canteenId", required = false) Long canteenId,
                              @RequestParam(value = "status", required = false) Integer status,
                              @RequestParam(value = "category", required = false) String category,
                              @RequestParam(value = "currentPage", defaultValue = "1") Integer currentPage,
                              @RequestParam(value = "pageSize", defaultValue = "10") Integer pageSize) {
        log.info("查询菜品: windowId={}, canteenId={}, status={}, category={}, page={}, size={}",
                windowId, canteenId, status, category, currentPage, pageSize);

        Page<TDish> result;
        if (canteenId != null) {
            // 食堂管理员 — 查该食堂所有窗口的菜品
            result = dishService.listByCanteen(canteenId, status, category, currentPage, pageSize);
        } else if (windowId != null) {
            // 单窗口查询（学生端传 status=1 只看上架且有库存的；管理员不传 status 看全部）
            result = dishService.listById(windowId, status, currentPage, pageSize);
        } else {
            // 全量查询（系统管理员的跨窗口场景，如秒杀活动选菜品）
            result = dishService.listAll(status, category, currentPage, pageSize);
        }
        return SaResult.data(result);
    }

    /**
     * 菜品统计（不分页，独立于列表接口）
     */
    @GetMapping("/stats")
    @Operation(summary = "菜品统计", description = "返回菜品总数、上架数、库存紧张数、售罄数（不分页）")
    public SaResult getDishStats(@RequestParam(value = "canteenId", required = false) Long canteenId,
                                 @RequestParam(value = "windowId", required = false) Long windowId) {
        log.info("菜品统计: canteenId={}, windowId={}", canteenId, windowId);
        return SaResult.data(dishService.getDishStats(canteenId, windowId));
    }

    /**
     * 新增菜品（窗口管理员权限）
     * @param tDish 菜品信息
     * @return 操作结果
     */
    @PostMapping
    @Operation(summary = "新增菜品", description = "窗口管理员添加新菜品")
    @SaCheckRole(value = {"system_admin", "canteen_admin"}, mode = SaMode.OR)
    public SaResult addDish(@RequestBody TDish tDish) {
        log.info("新增菜品: {}", tDish);
        int result = dishService.addDish(tDish);
        return result > 0 ? SaResult.ok("添加成功！") : SaResult.error("添加失败！");
    }

    /**
     * 更新菜品
     * @param id 路径参数:菜品ID
     * @param tDish 请求体:更新的字段(非null才生效)
     * @return 操作结果
     */
    @PutMapping("/{id}")
    @Operation(summary = "更新菜品")
    @SaCheckRole(value = {"system_admin", "canteen_admin"}, mode = SaMode.OR)
    public SaResult updateDish(@PathVariable("id") Long id, @RequestBody TDish tDish) {
        log.info("更新菜品: id={}, {}", id, tDish);

        // 1. 校验路径参数与请求体ID是否一致
        if (tDish.getId() != null && !tDish.getId().equals(id)) {
            return SaResult.error("路径ID与请求体ID不一致");
        }

        // 2. 校验菜品是否存在
        TDish existing = dishService.getById(id);
        if (existing == null) {
            return SaResult.error("菜品不存在");
        }

        // 3. 使用LambdaUpdateWrapper只更新非null字段
        LambdaUpdateWrapper<TDish> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(TDish::getId, id)
               .set(tDish.getName() != null, TDish::getName, tDish.getName())
               .set(tDish.getPrice() != null, TDish::getPrice, tDish.getPrice())
               .set(tDish.getImage() != null, TDish::getImage, tDish.getImage())
               .set(tDish.getCategory() != null, TDish::getCategory, tDish.getCategory())
               .set(tDish.getStock() != null, TDish::getStock, tDish.getStock())
               .set(tDish.getStatus() != null, TDish::getStatus, tDish.getStatus())
               .set(tDish.getDescription() != null, TDish::getDescription, tDish.getDescription())
               .set(TDish::getUpdateTime, LocalDateTime.now());

        boolean success = dishService.update(wrapper);
        return success ? SaResult.ok("更新成功") : SaResult.error("更新失败");
    }

    /**
     * 删除菜品
     * @param id
     * @return
     */
    @DeleteMapping("/{id}")
    @Operation(summary = "删除菜品")
    @SaCheckRole(value = {"system_admin", "canteen_admin"}, mode = SaMode.OR)
    public SaResult deleteDish(@PathVariable("id") Long id) {
        log.info("删除菜品{}", id);
        boolean removeById = dishService.removeById(id);
        return removeById ? SaResult.ok("删除成功！") : SaResult.error("删除失败！");
    }

    @PatchMapping("/{id}/stock")
    @SaCheckRole(value = {"system_admin", "canteen_admin"}, mode = SaMode.OR)
    public SaResult updateStockCount(@PathVariable("id") Long id, @RequestParam Integer stockCount) {
        log.info("更新库存数量");
        LambdaUpdateWrapper<TDish> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.set(TDish::getStock, stockCount)
                .eq(TDish::getId, id);
        boolean update = dishService.update(updateWrapper);
        return update ? SaResult.ok("更新库存成功！") : SaResult.error("更新库存失败！");
    }
}
