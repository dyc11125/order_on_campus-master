package com.dyc.ooc.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.dyc.ooc.domain.pojo.TSeckillActivity;
import com.dyc.ooc.domain.vo.SeckillActivityVO;

/**
* @author dyc
* @description 针对表【t_seckill_activity(秒杀活动表)】的数据库操作Service
*             含秒杀核心链路：库存预热 / Lua 原子抢购 / MQ 异步下单 / 失败回补
*/
public interface TSeckillActivityService extends IService<TSeckillActivity> {

    /**
     * 活动列表（游客可看，remaining 实时取自 Redis）
     *
     * @param currentUserId 当前登录用户 id（未登录传 null）：用于给每条活动标记 joined（是否已抢过）
     */
    Page<SeckillActivityVO> listActivities(Integer status, int page, int size, Long currentUserId);

    /**
     * 创建活动（校验：菜品存在且上架、秒杀价低于原价、时间合法）
     * 若临近开抢/已在窗口内，立即预热
     */
    TSeckillActivity createActivity(TSeckillActivity activity);

    /**
     * 更新活动：未开始的活动可改全部字段（改完重预热）；
     * 已开始的活动只允许改名称（防库存/时间账对不上）
     */
    TSeckillActivity updateActivity(Long id, TSeckillActivity update);

    /**
     * 下架活动：DB 置停用 + 删除 Redis 库存 key（立即失效）
     */
    void disableActivity(Long id);

    /**
     * 删除活动：仅「已停用/已结束」可删（进行中/未开始先下架）；
     * 删除 DB 行 + 清理 Redis 残留（库存 key + 该活动全部一人一单占位 key）；历史订单保留
     */
    void deleteActivity(Long id);

    /**
     * 预热单个活动：seckill:stock:{id} = 秒杀库存 - 已售（setIfAbsent 幂等，带 TTL）
     */
    void preheat(Long activityId);

    /**
     * 定时任务入口：扫描 60s 内开抢且未结束的启用活动并预热
     */
    void preheatUpcoming();

    /**
     * 抢购核心：信号量限流 → 活动校验 → Lua 原子预扣+一人一单 → MQ 异步下单
     * 失败（库存不足/已抢过/未预热/投递失败）抛 RuntimeException 带用户可读文案
     *
     * @return 成功提示文案
     */
    String doSeckill(Long activityId, Long userId, String pickupTimeSlot, String remark, String paymentMethod);

    /**
     * 回补（仅 Redis）：库存 +1（仅当 key 存在）+ 释放一人一单占位，不动 DB 已售
     * 调用时机：MQ 投递失败 / 消费者落库失败 —— 此时订单从未落库，已售也没 +1，不能减
     */
    void compensate(Long activityId, Long userId);

    /**
     * 取消回补：先做 {@link #compensate}，再把 DB 已售 -1
     * 调用时机：秒杀订单被取消（手动 / 超时）—— 创建时 incrSold 过，取消要回滚
     */
    void compensateOnCancel(Long activityId, Long userId);
}
