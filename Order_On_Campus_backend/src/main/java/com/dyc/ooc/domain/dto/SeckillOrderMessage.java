package com.dyc.ooc.domain.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 秒杀订单 MQ 消息体（抢购成功 → 投递到 seckill.order.queue → 消费者异步落库）
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SeckillOrderMessage {

    /** 秒杀活动ID */
    private Long activityId;

    /** 抢购用户ID */
    private Long userId;

    /** 取餐时段 */
    private String pickupTimeSlot;

    /** 备注 */
    private String remark;

    /** 支付方式 */
    private String paymentMethod;
}
