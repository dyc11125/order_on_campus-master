package com.dyc.ooc.controller;

import cn.dev33.satoken.annotation.SaCheckRole;
import cn.dev33.satoken.stp.StpUtil;
import cn.dev33.satoken.util.SaResult;
import com.dyc.ooc.domain.pojo.TSeckillActivity;
import com.dyc.ooc.service.TSeckillActivityService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 秒杀活动接口
 * <p>
 * 权限模型：
 * - GET /activities —— 游客可浏览（秒杀页在首页引流）
 * - POST /activities、PUT、disable、preheat —— system_admin（活动运营方）
 * - POST /activities/{id}/seckill —— student（抢购主体）
 */
@RestController
@Slf4j
@RequestMapping("/api/v1/seckill")
@Tag(name = "秒杀活动", description = "套餐限时秒杀：活动管理、库存预热、抢购")
public class SeckillController {

    @Autowired
    private TSeckillActivityService tSeckillActivityService;

    /**
     * 活动列表（公开：游客可看活动与剩余库存，抢购需登录）
     */
    @GetMapping("/activities")
    @Operation(summary = "秒杀活动列表", description = "游客可访问；remaining 实时取自 Redis，未预热回退 DB 口径；登录用户附带 joined（是否已抢过）")
    public SaResult list(@RequestParam(required = false) Integer status,
                         @RequestParam(defaultValue = "1") int page,
                         @RequestParam(defaultValue = "20") int size) {
        // 登录状态由控制器判定后传入 service，service 不依赖 Web 上下文（游客传 null）
        Long currentUserId = StpUtil.isLogin() ? StpUtil.getLoginIdAsLong() : null;
        return SaResult.data(tSeckillActivityService.listActivities(status, page, size, currentUserId));
    }

    /**
     * 创建活动（系统管理员）
     */
    @PostMapping("/activities")
    @SaCheckRole("system_admin")
    @Operation(summary = "创建秒杀活动", description = "校验秒杀价低于原价、时间合法；临近开抢自动预热")
    public SaResult create(@RequestBody TSeckillActivity activity) {
        try {
            tSeckillActivityService.createActivity(activity);
            log.info("[秒杀] 管理员创建活动: id={}, name={}", activity.getId(), activity.getName());
            return SaResult.ok("活动创建成功");
        } catch (RuntimeException e) {
            return SaResult.error(e.getMessage());
        }
    }

    /**
     * 更新活动（系统管理员；已开始的活动仅允许改名称）
     */
    @PutMapping("/activities/{id}")
    @SaCheckRole("system_admin")
    @Operation(summary = "更新秒杀活动", description = "未开始可全字段修改；已开始仅允许改名称（防止库存账对不上）")
    public SaResult update(@PathVariable Long id, @RequestBody TSeckillActivity activity) {
        try {
            tSeckillActivityService.updateActivity(id, activity);
            log.info("[秒杀] 管理员更新活动: id={}", id);
            return SaResult.ok("活动更新成功");
        } catch (RuntimeException e) {
            return SaResult.error(e.getMessage());
        }
    }

    /**
     * 下架活动（系统管理员）：DB 置停用 + 清 Redis 库存 key，立即失效
     */
    @PostMapping("/activities/{id}/disable")
    @SaCheckRole("system_admin")
    @Operation(summary = "下架秒杀活动", description = "置停用并删除 Redis 库存 key，立即失效")
    public SaResult disable(@PathVariable Long id) {
        try {
            tSeckillActivityService.disableActivity(id);
            log.info("[秒杀] 管理员下架活动: id={}", id);
            return SaResult.ok("活动已下架");
        } catch (RuntimeException e) {
            return SaResult.error(e.getMessage());
        }
    }

    /**
     * 删除活动（系统管理员）：仅「已停用/已结束」可删，删除后清理 Redis 残留 key
     */
    @DeleteMapping("/activities/{id}")
    @SaCheckRole("system_admin")
    @Operation(summary = "删除秒杀活动", description = "仅已停用/已结束的活动可删除；历史订单保留不受影响")
    public SaResult delete(@PathVariable Long id) {
        try {
            tSeckillActivityService.deleteActivity(id);
            log.info("[秒杀] 管理员删除活动: id={}", id);
            return SaResult.ok("活动已删除");
        } catch (RuntimeException e) {
            return SaResult.error(e.getMessage());
        }
    }

    /**
     * 手动预热（系统管理员，演示/压测用；正常由定时任务自动预热）
     */
    @PostMapping("/activities/{id}/preheat")
    @SaCheckRole("system_admin")
    @Operation(summary = "手动预热库存", description = "立即把活动库存写入 Redis（幂等）；正常由定时任务在开抢前自动执行")
    public SaResult preheat(@PathVariable Long id) {
        try {
            tSeckillActivityService.preheat(id);
            return SaResult.ok("预热完成");
        } catch (RuntimeException e) {
            return SaResult.error(e.getMessage());
        }
    }

    /**
     * 抢购（学生）：Lua 原子预扣 + 一人一单 + MQ 异步下单
     */
    @PostMapping("/activities/{id}/seckill")
    @SaCheckRole("student")
    @Operation(summary = "抢购套餐", description = "Redis Lua 原子预扣库存 + setnx 一人一单，成功后 MQ 异步创建订单")
    public SaResult seckill(@PathVariable Long id, @RequestBody(required = false) Map<String, String> body) {
        Long userId = StpUtil.getLoginIdAsLong();
        String pickupTimeSlot = body != null && body.get("pickupTimeSlot") != null
                ? body.get("pickupTimeSlot") : "11:30-12:00";
        String remark = body != null ? body.get("remark") : null;
        String paymentMethod = body != null && body.get("paymentMethod") != null
                ? body.get("paymentMethod") : "alipay";
        try {
            String message = tSeckillActivityService.doSeckill(id, userId, pickupTimeSlot, remark, paymentMethod);
            return SaResult.ok(message);
        } catch (RuntimeException e) {
            return SaResult.error(e.getMessage());
        }
    }
}
