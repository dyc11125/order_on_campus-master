package com.dyc.ooc.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.annotation.EnableRabbit;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.HashMap;
import java.util.Map;

/**
 * RabbitMQ 配置 —— 订单超时自动取消
 * <p>
 * 队列和交换机声明：无条件执行（应用启动时自动创建）。
 * 消费者见 OrderTimeoutConsumer，使用 @ConditionalOnBean(RabbitTemplate.class) 条件加载。
 */
@Configuration
@EnableRabbit
public class RabbitMQConfig {

    /** 延迟队列（带 TTL，超时取消） */
    public static final String DELAY_QUEUE = "order.delay.queue";
    /** 死信交换机 */
    public static final String DLX_EXCHANGE = "order.cancel.exchange";
    /** 死信队列（消费者监听 — 超时取消） */
    public static final String CANCEL_QUEUE = "order.cancel.queue";
    /** 路由键 */
    public static final String ROUTING_KEY = "order.cancel";

    /** 取餐超时延迟队列（制作完成后 24h 自动确认取餐） */
    public static final String PICKUP_DELAY_QUEUE = "order.pickup.delay.queue";
    public static final String PICKUP_QUEUE = "order.pickup.queue";
    public static final String PICKUP_ROUTING_KEY = "order.pickup";

    /** 秒杀订单交换机/队列（抢购成功后异步落库，削峰） */
    public static final String SECKILL_EXCHANGE = "seckill.exchange";
    public static final String SECKILL_QUEUE = "seckill.order.queue";
    public static final String SECKILL_ROUTING_KEY = "seckill.order";

    // ======================== 死信交换机 + 死信队列 ========================

    /**
     * 死信交换机（Direct 类型）
     * 延迟队列超时后，消息会路由到这里
     */
    @Bean
    public DirectExchange orderCancelExchange() {
        return new DirectExchange(DLX_EXCHANGE, true, false);
    }

    /**
     * 死信队列 —— 消费者真正监听的队列
     */
    @Bean
    public Queue orderCancelQueue() {
        return QueueBuilder.durable(CANCEL_QUEUE).build();
    }

    /**
     * 绑定：死信队列 ← 死信交换机
     */
    @Bean
    public Binding orderCancelBinding() {
        return BindingBuilder.bind(orderCancelQueue())
                .to(orderCancelExchange())
                .with(ROUTING_KEY);
    }

    // ======================== 延迟队列（TTL） ========================

    /**
     * 延迟队列 —— 消息进来后等 24 小时，没人消费就变死信
     * <p>
     * x-message-ttl: 消息存活时间（毫秒），24h = 86400000ms
     * x-dead-letter-exchange: 超时后转发到哪个交换机
     * x-dead-letter-routing-key: 转发时的路由键
     */
    @Bean
    public Queue orderDelayQueue() {
        Map<String, Object> args = new HashMap<>();
        args.put("x-message-ttl", 86400000); // 24小时
        args.put("x-dead-letter-exchange", DLX_EXCHANGE);
        args.put("x-dead-letter-routing-key", ROUTING_KEY);
        return QueueBuilder.durable(DELAY_QUEUE).withArguments(args).build();
    }

    // ======================== 取餐超时队列 ========================

    @Bean
    public Queue orderPickupQueue() {
        return QueueBuilder.durable(PICKUP_QUEUE).build();
    }

    @Bean
    public Binding orderPickupBinding() {
        return BindingBuilder.bind(orderPickupQueue())
                .to(orderCancelExchange())
                .with(PICKUP_ROUTING_KEY);
    }

    @Bean
    public Queue orderPickupDelayQueue() {
        Map<String, Object> args = new HashMap<>();
        args.put("x-message-ttl", 86400000); // 24小时
        args.put("x-dead-letter-exchange", DLX_EXCHANGE);
        args.put("x-dead-letter-routing-key", PICKUP_ROUTING_KEY);
        return QueueBuilder.durable(PICKUP_DELAY_QUEUE).withArguments(args).build();
    }

    // ======================== 秒杀订单队列（削峰） ========================

    /**
     * 秒杀交换机（Direct 类型）
     */
    @Bean
    public DirectExchange seckillExchange() {
        return new DirectExchange(SECKILL_EXCHANGE, true, false);
    }

    /**
     * 秒杀订单队列 —— 抢购成功后消费者异步落库创建订单
     */
    @Bean
    public Queue seckillOrderQueue() {
        return QueueBuilder.durable(SECKILL_QUEUE).build();
    }

    /**
     * 绑定：秒杀订单队列 ← 秒杀交换机
     */
    @Bean
    public Binding seckillOrderBinding() {
        return BindingBuilder.bind(seckillOrderQueue())
                .to(seckillExchange())
                .with(SECKILL_ROUTING_KEY);
    }
}
