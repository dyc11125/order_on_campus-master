package com.dyc.ooc.controller;

import cn.dev33.satoken.annotation.SaCheckRole;
import cn.dev33.satoken.annotation.SaMode;
import cn.dev33.satoken.stp.StpUtil;
import cn.dev33.satoken.util.SaResult;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dyc.ooc.domain.pojo.TEvaluation;
import com.dyc.ooc.domain.pojo.TUser;
import com.dyc.ooc.domain.vo.EvaluationPageVO;
import com.dyc.ooc.domain.vo.EvaluationVO;
import com.dyc.ooc.service.TEvaluationService;
import com.dyc.ooc.service.TUserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@Slf4j
@RequestMapping("/api/v1/evaluations")
@Tag(name = "评价管理", description = "提交评价、查看窗口评价、回复评价等相关接口")
public class EvaluationController {

    @Autowired
    private TEvaluationService tEvaluationService;

    @Autowired
    private TUserService tUserService;

    /**
     * 8.1 提交评价（支持带订单或不带订单）
     */
    @PostMapping
    @Operation(summary = "提交评价", description = "提交评价，可关联订单或仅窗口评价")
    public SaResult submit(@RequestBody Map<String, Object> body) {
        Long userId = StpUtil.getLoginIdAsLong();
        Long orderId = body.get("orderId") != null ? Long.valueOf(body.get("orderId").toString()) : null;
        Long windowId = body.get("windowId") != null ? Long.valueOf(body.get("windowId").toString()) : null;
        Integer rating = (Integer) body.get("rating");
        String content = (String) body.get("content");

        if (rating == null || rating < 1 || rating > 5) {
            return SaResult.error("评分必须在1-5之间");
        }
        if (windowId == null && orderId == null) {
            return SaResult.error("请提供窗口ID或订单ID");
        }

        try {
            TEvaluation evaluation;
            if (orderId != null) {
                evaluation = tEvaluationService.submitEvaluation(userId, orderId, rating, content);
            } else {
                evaluation = tEvaluationService.submitWindowReview(userId, windowId, rating, content);
            }
            log.info("用户{}提交了{}星评价", userId, rating);
            return SaResult.ok("评价成功").setCode(201);
        } catch (RuntimeException e) {
            return SaResult.error(e.getMessage());
        }
    }

    /**
     * 获取当前用户在某窗口已完成的可评价订单（用于评论时选择）
     */
    @GetMapping("/my-orders")
    @Operation(summary = "获取可评价订单", description = "查询当前用户在指定窗口已完成但未评价的订单")
    public SaResult myOrdersForWindow(@RequestParam Long windowId) {
        Long userId = StpUtil.getLoginIdAsLong();
        List<Map<String, Object>> orders = tEvaluationService.getMyCompletedOrdersForWindow(userId, windowId);
        return SaResult.data(orders);
    }

    /**
     * 8.1b 获取当前用户对指定订单的评价（订单详情页"我的评价"用，含老板回复）
     */
    @GetMapping("/order/{orderId}")
    @Operation(summary = "获取订单评价", description = "查询当前用户对指定订单的最新评价，未评价返回 data 为 null")
    public SaResult myEvaluationByOrder(@PathVariable Long orderId) {
        Long userId = StpUtil.getLoginIdAsLong();
        TEvaluation evaluation = tEvaluationService.getMyEvaluationByOrder(userId, orderId);
        return SaResult.data(evaluation);
    }

    /**
     * 8.2 获取窗口评价列表
     */
    @GetMapping
    @Operation(summary = "获取窗口评价列表", description = "分页查询指定窗口的评价，含评分统计")
    public SaResult list(@RequestParam(required = false) Long windowId,
                         @RequestParam(defaultValue = "1") int page,
                         @RequestParam(defaultValue = "10") int size) {
        if (windowId == null) {
            // 不传windowId时返回所有评价（管理端用），带userName
            List<TEvaluation> all = tEvaluationService.list();
            List<Map<String, Object>> result = new java.util.ArrayList<>();
            for (TEvaluation e : all) {
                Map<String, Object> m = new java.util.HashMap<>();
                m.put("id", e.getId());
                m.put("orderId", e.getOrderId());
                m.put("userId", e.getUserId());
                m.put("windowId", e.getWindowId());
                m.put("rating", e.getRating());
                m.put("content", e.getContent());
                m.put("reply", e.getReply());
                m.put("createTime", e.getCreateTime());
                // 查用户名
                TUser user = tUserService.getById(e.getUserId());
                m.put("userName", user != null ? user.getUsername() : "未知");
                result.add(m);
            }
            return SaResult.data(result);
        }
        EvaluationPageVO result = tEvaluationService.getWindowEvaluations(windowId, page, size);
        return SaResult.data(result);
    }

    /**
     * 8.3 回复评价（食堂管理员）
     */
    @PostMapping("/{id}/reply")
    @Operation(summary = "回复评价", description = "食堂管理员对评价进行回复")
    @SaCheckRole(value = {"canteen_admin", "system_admin"}, mode = SaMode.OR)
    public SaResult reply(@PathVariable Long id, @RequestBody Map<String, String> body) {
        String reply = body.get("reply");
        if (reply == null || reply.trim().isEmpty()) {
            return SaResult.error("回复内容不能为空");
        }
        try {
            tEvaluationService.replyEvaluation(id, reply);
            log.info("回复评价 id={}", id);
            return SaResult.ok("回复成功");
        } catch (RuntimeException e) {
            return SaResult.error(e.getMessage());
        }
    }

    /**
     * 8.4 获取我的评价列表
     */
    @GetMapping("/my")
    @Operation(summary = "获取我的评价列表", description = "分页查询当前用户的评价记录")
    public SaResult myEvaluations(@RequestParam(defaultValue = "1") int page,
                                  @RequestParam(defaultValue = "10") int size) {
        Long userId = StpUtil.getLoginIdAsLong();
        Page<EvaluationVO> result = tEvaluationService.getMyEvaluations(userId, page, size);
        return SaResult.data(result);
    }

}
