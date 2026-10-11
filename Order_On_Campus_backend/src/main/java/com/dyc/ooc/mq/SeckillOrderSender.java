package com.dyc.ooc.mq;

import com.dyc.ooc.config.RabbitMQConfig;
import com.dyc.ooc.domain.dto.SeckillOrderMessage;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 秒杀订单消息发送者 —— 抢购成功 → 投递 MQ → 消费者异步落库（削峰）
 */
@Slf4j
@Component
public class SeckillOrderSender {

    @Autowired(required = false)
    private RabbitTemplate rabbitTemplate;

    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 发送秒杀下单消息
     *
     * @return true 投递成功；false 投递失败（调用方负责回补 Redis 库存）
     */
    public boolean send(SeckillOrderMessage message) {
        if (rabbitTemplate == null) {
            log.warn("[MQ] RabbitMQ 未连接，秒杀下单消息投递失败: activityId={}, userId={}",
                    message.getActivityId(), message.getUserId());
            return false;
        }
        try {
            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.SECKILL_EXCHANGE,
                    RabbitMQConfig.SECKILL_ROUTING_KEY,
                    objectMapper.writeValueAsString(message));
            log.info("[MQ] 秒杀下单消息已投递: activityId={}, userId={}", message.getActivityId(), message.getUserId());
            return true;
        } catch (Exception e) {
            log.error("[MQ] 秒杀下单消息投递失败: activityId={}, userId={}",
                    message.getActivityId(), message.getUserId(), e);
            return false;
        }
    }
}
