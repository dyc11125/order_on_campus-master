package com.dyc.ooc.mq;

import com.dyc.ooc.domain.dto.SeckillOrderMessage;
import com.dyc.ooc.service.TOrderService;
import com.dyc.ooc.service.TSeckillActivityService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rabbitmq.client.Channel;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * 秒杀订单消费者 —— 异步落库（削峰）
 * <p>
 * 抢购接口只做 Redis 预扣 + 发消息，真正的订单创建（扣菜品库存、生成订单号、
 * 发超时消息）在这里慢慢做。落库失败 → 回补 Redis 库存 + 释放一人一单占位。
 * <p>
 * 注意 1：本方法故意不加 @Transactional——落库逻辑自身带事务（createSeckillOrder），
 * 失败时它的内部事务自行回滚，这里捕获异常做回补即可；
 * 若给监听方法加事务，内部异常会把外层事务标记 rollback-only，回补写不进。
 * <p>
 * 注意 2：不要给消费者加 @ConditionalOnBean(RabbitTemplate.class)——RabbitTemplate
 * 是自动配置 Bean，组件扫描阶段还没注册，条件恒为 false 导致消费者从不启动
 * （消息在队列里无限堆积）。RabbitMQ 断连时监听容器会自行重连，无需条件保护。
 */
@Slf4j
@Component
public class SeckillOrderConsumer {

    @Autowired
    private TOrderService tOrderService;

    @Autowired
    private TSeckillActivityService tSeckillActivityService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @RabbitListener(queues = "seckill.order.queue")
    public void handleSeckillOrder(String json, Channel channel,
                                   @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag) throws IOException {
        try {
            SeckillOrderMessage message = objectMapper.readValue(json, SeckillOrderMessage.class);
            log.info("[MQ] 收到秒杀下单消息: activityId={}, userId={}", message.getActivityId(), message.getUserId());
            try {
                tOrderService.createSeckillOrder(
                        message.getActivityId(), message.getUserId(),
                        message.getPickupTimeSlot(), message.getRemark(), message.getPaymentMethod());
                log.info("[MQ] 秒杀订单落库成功: activityId={}, userId={}", message.getActivityId(), message.getUserId());
            } catch (Exception e) {
                // 落库失败（菜品库存不足 / 一人一单唯一索引撞 / 其他）→ 回补，保证名额不丢；
                // 订单没落库 = 没计入已售，这里的回补只碰 Redis（库存+占位），不动 sold
                log.warn("[MQ] 秒杀订单落库失败，回补库存: activityId={}, userId={}, 原因: {}",
                        message.getActivityId(), message.getUserId(), e.getMessage());
                tSeckillActivityService.compensate(message.getActivityId(), message.getUserId());
            }
        } catch (Exception e) {
            // 消息体本身不可解析：日志记录后丢弃，避免死循环重投
            log.error("[MQ] 秒杀下单消息解析失败，丢弃: {}", json, e);
        } finally {
            channel.basicAck(deliveryTag, false);
        }
    }
}
