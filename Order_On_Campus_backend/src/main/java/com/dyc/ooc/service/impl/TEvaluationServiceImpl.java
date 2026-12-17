package com.dyc.ooc.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.dyc.ooc.domain.pojo.TEvaluation;
import com.dyc.ooc.domain.pojo.TOrder;
import com.dyc.ooc.domain.pojo.TOrderDetail;
import com.dyc.ooc.domain.pojo.TUser;
import com.dyc.ooc.domain.vo.EvaluationPageVO;
import com.dyc.ooc.domain.vo.EvaluationVO;
import com.dyc.ooc.mapper.TEvaluationMapper;
import com.dyc.ooc.mapper.TOrderDetailMapper;
import com.dyc.ooc.service.TEvaluationService;
import com.dyc.ooc.service.TOrderService;
import com.dyc.ooc.service.TUserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
* @author dyc
* @description 针对表【t_evaluation(评价表)】的数据库操作Service实现
* @createDate 2026-06-15 18:44:49
*/
@Service
public class TEvaluationServiceImpl extends ServiceImpl<TEvaluationMapper, TEvaluation>
    implements TEvaluationService{

    @Autowired
    private TOrderService tOrderService;

    @Autowired
    private TUserService tUserService;

    @Autowired
    private TOrderDetailMapper tOrderDetailMapper;

    @Override
    @Transactional
    public TEvaluation submitEvaluation(Long userId, Long orderId, Integer rating, String content) {
        // 1. 校验订单是否存在且属于当前用户
        TOrder order = tOrderService.getById(orderId);
        if (order == null || !order.getUserId().equals(userId)) {
            throw new RuntimeException("订单不存在或无权评价");
        }
        // 2. 校验订单状态：只有已取餐(3)才能评价
        if (order.getStatus() != 3) {
            throw new RuntimeException("订单尚未取餐，无法评价");
        }
        // 3. 保存评价（支持同一订单多次评价）
        //    ⚠️ 榜单/评分聚合必须按 order_id 去重、只取最新一条，
        //    口径见 docs/sql/migrate_platform_phase1.sql 顶部「决策 1」
        TEvaluation evaluation = new TEvaluation();
        evaluation.setOrderId(orderId);
        evaluation.setUserId(userId);
        evaluation.setWindowId(order.getWindowId());
        evaluation.setRating(rating);
        evaluation.setContent(content);
        evaluation.setCreateTime(new Date());
        this.save(evaluation);
        return evaluation;
    }

    @Override
    public TEvaluation getMyEvaluationByOrder(Long userId, Long orderId) {
        LambdaQueryWrapper<TEvaluation> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TEvaluation::getUserId, userId)
                .eq(TEvaluation::getOrderId, orderId)
                .orderByDesc(TEvaluation::getCreateTime)
                .last("LIMIT 1");
        return this.getOne(wrapper);
    }

    @Override
    public EvaluationPageVO getWindowEvaluations(Long windowId, int page, int size) {
        // 1. 分页查询评价
        LambdaQueryWrapper<TEvaluation> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TEvaluation::getWindowId, windowId);
        wrapper.orderByDesc(TEvaluation::getCreateTime);
        Page<TEvaluation> pageResult = this.page(new Page<>(page, size), wrapper);

        // 2. 计算平均评分和总数
        LambdaQueryWrapper<TEvaluation> statWrapper = new LambdaQueryWrapper<>();
        statWrapper.eq(TEvaluation::getWindowId, windowId);
        List<TEvaluation> allEvals = this.list(statWrapper);

        double avgRating = allEvals.stream()
                .mapToInt(TEvaluation::getRating)
                .average()
                .orElse(0.0);
        long totalCount = allEvals.size();

        // 3. 评分分布统计
        Map<String, Integer> distribution = new LinkedHashMap<>();
        distribution.put("5star", 0);
        distribution.put("4star", 0);
        distribution.put("3star", 0);
        distribution.put("2star", 0);
        distribution.put("1star", 0);
        for (TEvaluation e : allEvals) {
            String key = e.getRating() + "star";
            distribution.merge(key, 1, Integer::sum);
        }

        // 4. 批量查询用户名
        List<Long> userIds = pageResult.getRecords().stream()
                .map(TEvaluation::getUserId)
                .distinct()
                .collect(Collectors.toList());
        Map<Long, String> userNameMap = new HashMap<>();
        if (!userIds.isEmpty()) {
            List<TUser> users = tUserService.listByIds(userIds);
            for (TUser user : users) {
                userNameMap.put(user.getId(), user.getUsername());
            }
        }

        // 5. 批量查订单（订单号+详情菜品）
        List<Long> orderIds = pageResult.getRecords().stream()
                .map(TEvaluation::getOrderId).filter(Objects::nonNull)
                .distinct().collect(Collectors.toList());
        Map<Long, String> orderNoMap = new HashMap<>();
        Map<Long, List<String>> orderItemsMap = new HashMap<>();
        if (!orderIds.isEmpty()) {
            List<TOrder> orders = tOrderService.listByIds(orderIds);
            for (TOrder o : orders) orderNoMap.put(o.getId(), o.getOrderNo());
            List<TOrderDetail> details = tOrderDetailMapper.selectList(
                new LambdaQueryWrapper<TOrderDetail>().in(TOrderDetail::getOrderId, orderIds));
            for (TOrderDetail d : details) {
                orderItemsMap.computeIfAbsent(d.getOrderId(), k -> new ArrayList<>())
                             .add(d.getDishName() + "×" + d.getQuantity());
            }
        }

        // 6. 组装 VO
        List<EvaluationVO> records = pageResult.getRecords().stream().map(e -> {
            EvaluationVO vo = new EvaluationVO();
            vo.setId(e.getId());
            vo.setOrderId(e.getOrderId());
            vo.setOrderNo(e.getOrderId() != null ? orderNoMap.get(e.getOrderId()) : null);
            vo.setUserName(userNameMap.getOrDefault(e.getUserId(), "未知用户"));
            vo.setRating(e.getRating());
            vo.setContent(e.getContent());
            vo.setReply(e.getReply());
            vo.setCreateTime(e.getCreateTime());
            vo.setOrderItems(orderItemsMap.get(e.getOrderId()));
            return vo;
        }).collect(Collectors.toList());

        // 7. 包装返回
        EvaluationPageVO result = new EvaluationPageVO();
        result.setRecords(records);
        result.setAvgRating(Math.round(avgRating * 10.0) / 10.0); // 保留1位小数
        result.setTotalCount(totalCount);
        result.setRatingDistribution(distribution);
        return result;
    }

    @Override
    public boolean replyEvaluation(Long evaluationId, String reply) {
        TEvaluation evaluation = this.getById(evaluationId);
        if (evaluation == null) {
            throw new RuntimeException("评价不存在");
        }
        evaluation.setReply(reply);
        evaluation.setReplyTime(new Date());
        return this.updateById(evaluation);
    }

    @Override
    public TEvaluation submitWindowReview(Long userId, Long windowId, Integer rating, String content) {
        return submitWindowReview(userId, windowId, null, rating, content);
    }

    @Override
    public List<Map<String, Object>> getMyCompletedOrdersForWindow(Long userId, Long windowId) {
        LambdaQueryWrapper<TOrder> orderWrapper = new LambdaQueryWrapper<>();
        orderWrapper.eq(TOrder::getUserId, userId)
                    .eq(TOrder::getWindowId, windowId)
                    .eq(TOrder::getStatus, 3) // 已取餐
                    .orderByDesc(TOrder::getCreateTime);
        List<TOrder> orders = tOrderService.list(orderWrapper);

        List<Map<String, Object>> result = new ArrayList<>();
        for (TOrder o : orders) {
            // 查订单详情
            LambdaQueryWrapper<TOrderDetail> detailWrapper = new LambdaQueryWrapper<>();
            detailWrapper.eq(TOrderDetail::getOrderId, o.getId());
            List<TOrderDetail> details = tOrderDetailMapper.selectList(detailWrapper);
            List<String> items = details.stream()
                    .map(d -> d.getDishName() + "×" + d.getQuantity())
                    .collect(Collectors.toList());

            Map<String, Object> map = new HashMap<>();
            map.put("orderId", o.getId());
            map.put("orderNo", o.getOrderNo());
            map.put("items", items);
            map.put("totalAmount", o.getTotalAmount());
            result.add(map);
        }
        return result;
    }

    public TEvaluation submitWindowReview(Long userId, Long windowId, Long orderId,
                                           Integer rating, String content) {
        // ⚠️ 榜单口径（docs/sql/migrate_platform_phase1.sql 决策 1）：
        //    本方法允许 orderId=null（不校验订单），这类窗口级评价只用于详情页展示，
        //    不计入评分/榜单聚合；聚合只统计 order_id IS NOT NULL 且按订单去重后的最新一条。
        // 如果指定了订单，校验归属
        if (orderId != null) {
            TOrder order = tOrderService.getById(orderId);
            if (order == null || !order.getUserId().equals(userId)) {
                throw new RuntimeException("订单不存在或无权操作");
            }
        }

        TEvaluation evaluation = new TEvaluation();
        evaluation.setOrderId(orderId); // 可为 null
        evaluation.setUserId(userId);
        evaluation.setWindowId(windowId);
        evaluation.setRating(rating);
        evaluation.setContent(content);
        evaluation.setCreateTime(new Date());
        this.save(evaluation);
        return evaluation;
    }

    @Override
    public Page<EvaluationVO> getMyEvaluations(Long userId, int page, int size) {
        LambdaQueryWrapper<TEvaluation> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TEvaluation::getUserId, userId);
        wrapper.orderByDesc(TEvaluation::getCreateTime);
        Page<TEvaluation> pageResult = this.page(new Page<>(page, size), wrapper);

        // 查订单详情
        List<Long> orderIds = pageResult.getRecords().stream()
                .map(TEvaluation::getOrderId).filter(Objects::nonNull)
                .distinct().collect(Collectors.toList());
        Map<Long, List<String>> orderItemsMap = new HashMap<>();
        if (!orderIds.isEmpty()) {
            List<TOrderDetail> details = tOrderDetailMapper.selectList(
                new LambdaQueryWrapper<TOrderDetail>().in(TOrderDetail::getOrderId, orderIds));
            for (TOrderDetail d : details) {
                orderItemsMap.computeIfAbsent(d.getOrderId(), k -> new ArrayList<>())
                             .add(d.getDishName() + "×" + d.getQuantity());
            }
        }

        String userName = tUserService.getById(userId).getUsername();
        List<EvaluationVO> records = pageResult.getRecords().stream().map(e -> {
            EvaluationVO vo = new EvaluationVO();
            vo.setId(e.getId());
            vo.setUserName(userName);
            vo.setRating(e.getRating());
            vo.setContent(e.getContent());
            vo.setReply(e.getReply());
            vo.setCreateTime(e.getCreateTime());
            vo.setOrderItems(orderItemsMap.get(e.getOrderId()));
            return vo;
        }).collect(Collectors.toList());

        Page<EvaluationVO> result = new Page<>(page, size);
        result.setRecords(records);
        result.setTotal(pageResult.getTotal());
        return result;
    }

}




