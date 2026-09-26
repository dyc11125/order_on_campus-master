package com.dyc.ooc.mq;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dyc.ooc.domain.pojo.TOrder;
import com.dyc.ooc.domain.pojo.TOrderDetail;
import com.dyc.ooc.mapper.TDishMapper;
import com.dyc.ooc.mapper.TOrderDetailMapper;
import com.dyc.ooc.mapper.TOrderMapper;
import com.dyc.ooc.domain.pojo.TDish;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import com.rabbitmq.client.Channel;

import java.io.IOException;
import java.util.List;

/**
 * 订单超时取消 —— 消费者
 * <p>
 * 监听死信队列，24 小时后收到延迟消息，
 * 检查订单状态：仍为待支付(status=0) → 删除订单 + 恢复库存
 *               已支付/已取消 → 忽略
 */
@Slf4j
@Component
@ConditionalOnBean(RabbitTemplate.class)
public class OrderTimeoutConsumer {

    @Autowired
    private TOrderMapper tOrderMapper;
    @Autowired
    private TOrderDetailMapper tOrderDetailMapper;
    @Autowired
    private TDishMapper tDishMapper;

    @RabbitListener(queues = "order.cancel.queue")
    @Transactional
    public void handleOrderTimeout(String orderIdStr, Channel channel,
                                    @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag) throws IOException {
        try {
            Long orderId = Long.parseLong(orderIdStr);
            log.info("[MQ] 收到订单超时检查消息: orderId={}", orderId);

            TOrder order = tOrderMapper.selectById(orderId);
            if (order == null) {
                log.info("[MQ] 订单 {} 不存在（可能已被删除），跳过", orderId);
                return;
            }

            if (order.getStatus() == 0) {
                log.warn("[MQ] 订单 {} 超时未支付，自动取消", orderId);
                // 1. 恢复库存
                LambdaQueryWrapper<TOrderDetail> detailWrapper = new LambdaQueryWrapper<>();
                detailWrapper.eq(TOrderDetail::getOrderId, orderId);
                List<TOrderDetail> details = tOrderDetailMapper.selectList(detailWrapper);
                for (TOrderDetail detail : details) {
                    TDish dish = tDishMapper.selectById(detail.getDishId());
                    if (dish != null) {
                        dish.setStock(dish.getStock() + detail.getQuantity());
                        dish.setSales(dish.getSales() - detail.getQuantity());
                        tDishMapper.updateById(dish);
                    }
                }
                // 2. 删除订单详情
                tOrderDetailMapper.delete(detailWrapper);
                // 3. 删除订单
                tOrderMapper.deleteById(orderId);
                log.info("[MQ] 订单 {} 已自动取消并恢复库存", orderId);
            } else {
                log.info("[MQ] 订单 {} 状态为 {}（已处理），跳过", orderId, order.getStatus());
            }
        } catch (Exception e) {
            log.error("[MQ] 处理订单超时消息失败: orderId={}", orderIdStr, e);
        } finally {
            channel.basicAck(deliveryTag, false);
        }
    }

    @RabbitListener(queues = "order.pickup.queue")
    @Transactional
    public void handlePickupTimeout(String orderIdStr, Channel channel,
                                     @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag) throws IOException {
        try {
            Long orderId = Long.parseLong(orderIdStr);
            log.info("[MQ] 收到取餐超时检查消息: orderId={}", orderId);
            TOrder order = tOrderMapper.selectById(orderId);
            if (order == null) {
                log.info("[MQ] 订单 {} 不存在，跳过", orderId);
                return;
            }
            if (order.getStatus() == 2) {
                order.setStatus(3);
                order.setPickupTime(new java.util.Date());
                tOrderMapper.updateById(order);
                log.info("[MQ] 订单 {} 超时未取餐，自动确认已取餐", orderId);
            } else {
                log.info("[MQ] 订单 {} 状态为 {}，跳过自动取餐", orderId, order.getStatus());
            }
        } catch (Exception e) {
            log.error("[MQ] 取餐超时处理失败: orderId={}", orderIdStr, e);
        } finally {
            channel.basicAck(deliveryTag, false);
        }
    }
}
