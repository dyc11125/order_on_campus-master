package com.dyc.ooc.mq;

import com.dyc.ooc.config.RabbitMQConfig;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 订单超时取消 —— 消息发送者
 */
@Slf4j
@Component
public class OrderDelaySender {

    @Autowired(required = false)
    private RabbitTemplate rabbitTemplate;

    /**
     * 发送订单超时检查消息
     *
     * @param orderId 订单ID
     */
    public void sendOrderTimeoutMessage(Long orderId) {
        if (rabbitTemplate == null) {
            log.warn("[MQ] RabbitMQ 未连接，跳过订单超时消息: orderId={}", orderId);
            return;
        }
        try {
            rabbitTemplate.convertAndSend(
                    "",                       // default exchange
                    RabbitMQConfig.DELAY_QUEUE, // routing key = 延迟队列名
                    String.valueOf(orderId)   // 消息体：订单ID
            );
            log.info("[MQ] 订单超时消息已发送: orderId={}", orderId);
        } catch (Exception e) {
            log.error("[MQ] 订单超时消息发送失败: orderId={}", orderId, e);
        }
    }

    /** 发送取餐超时消息（制作完成后 24h 自动确认取餐） */
    public void sendPickupTimeoutMessage(Long orderId) {
        if (rabbitTemplate == null) {
            log.warn("[MQ] RabbitMQ 未连接，跳过取餐超时消息: orderId={}", orderId);
            return;
        }
        try {
            rabbitTemplate.convertAndSend("", RabbitMQConfig.PICKUP_DELAY_QUEUE, String.valueOf(orderId));
            log.info("[MQ] 取餐超时消息已发送: orderId={}", orderId);
        } catch (Exception e) {
            log.error("[MQ] 取餐超时消息发送失败: orderId={}", orderId, e);
        }
    }
}
