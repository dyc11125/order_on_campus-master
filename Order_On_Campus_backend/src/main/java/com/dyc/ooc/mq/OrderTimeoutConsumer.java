package com.dyc.ooc.mq;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dyc.ooc.domain.pojo.TOrder;
import com.dyc.ooc.domain.pojo.TOrderDetail;
import com.dyc.ooc.mapper.TDishMapper;
import com.dyc.ooc.mapper.TOrderDetailMapper;
import com.dyc.ooc.mapper.TOrderMapper;
import com.dyc.ooc.domain.vo.AlipayTradeVO;
import com.dyc.ooc.service.AlipayService;
import com.dyc.ooc.service.TOrderService;
import com.dyc.ooc.service.TSeckillActivityService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import com.rabbitmq.client.Channel;

import java.io.IOException;
import java.util.List;

/**
 * 订单超时取消 —— 消费者
 * <p>
 * 监听死信队列，待支付窗口（15 分钟，见 RabbitMQConfig.orderDelayQueue 的 x-message-ttl）过后收到延迟消息，
 * 检查订单状态：仍为待支付(status=0) → <b>先向支付宝确认没付过</b> → 删除订单 + 恢复库存
 *               已支付/已取消 → 忽略
 * <p>
 * 这里的「先确认」是 2026-07-30 接入支付宝时补的<b>补单检查</b>：
 * 本方法是全项目唯一物理删除订单的地方，删之前必须确认钱没收到过，否则就是"钱收了、单没了"。
 * <p>
 * 注意：不要加 @ConditionalOnBean(RabbitTemplate.class)——RabbitTemplate 是自动配置
 * Bean，组件扫描阶段还没注册，条件恒为 false 导致消费者从不启动（2026-09-29 排查
 * 发现 cancel/pickup 队列堆积正是此原因）。RabbitMQ 断连时监听容器自行重连即可。
 */
@Slf4j
@Component
public class OrderTimeoutConsumer {

    @Autowired
    private TOrderMapper tOrderMapper;
    @Autowired
    private TOrderDetailMapper tOrderDetailMapper;
    @Autowired
    private TDishMapper tDishMapper;
    @Autowired
    private TSeckillActivityService tSeckillActivityService;
    @Autowired
    private AlipayService alipayService;
    @Autowired
    private TOrderService tOrderService;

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
                // ========== 补单检查：删单之前先确认这单是不是已经付过款了 ==========
                // 本方法是全项目唯一会**物理删除订单**的地方，而删除是不可逆的：
                // 用户可能在支付宝收银台付完款，但既没跳回来（主动查询没被触发）、
                // 异步通知也到不了本机（localhost 没有公网地址），本地看状态仍是「待支付」。
                // 不查就删 = 钱收了、单没了、库存还白回补了一次，是"不丢单"最严重的破口。
                // 所以先反向问一次支付宝，确认没付才继续取消。
                AlipayTradeVO trade = null;
                boolean queried = false;
                try {
                    trade = alipayService.queryTrade(order.getOrderNo());
                    queried = true;
                } catch (Exception e) {
                    // 查询失败（网络不通等）按"未支付"继续取消，已知取舍：
                    // 消息已经 ack、不会重投，卡住不处理等于订单永远停在待支付（确定性的损害），
                    // 而"付了却被删"是概率性的、且有 ERROR 日志可追。
                    // 严格做法是让消息重回队列重试，但要额外设计重试上限，否则支付宝一挂队列就被打爆。
                    log.error("[MQ] 超时取消前查询支付宝失败，按未支付处理 orderNo={}", order.getOrderNo(), e);
                }

                if (queried && trade.isPaid()) {
                    // 订单其实已经付过了 → 不能删！改为补齐落库，这就是「补单」。
                    try {
                        tOrderService.markPaidByAlipay(order.getId(), trade.getTradeNo(), trade.getTotalAmount());
                        log.warn("[MQ] 订单 {} 实际已支付，已转为落库，不再自动取消", orderId);
                    } catch (Exception e) {
                        // 补单失败（如金额对不上）：订单保持「待支付」原样躺着等人排查，
                        // 也绝不能继续往下走删单 —— 停在待支付还能人工处理，删了就真找不回来了
                        log.error("[MQ] 补单失败，订单保持待支付、不再自动取消 orderId={}", orderId, e);
                    }
                    return;
                }

                log.warn("[MQ] 订单 {} 超时未支付，自动取消", orderId);

                // 关掉支付宝侧的交易，否则本地订单已删、用户还能在收银台继续把这一单付掉。
                // 交易不存在时不必调（订单从未发起过支付，close 必然返回 ACQ.TRADE_NOT_EXIST，白跑一趟）；
                // 查询失败时则调一次做尽力而为的兜底。
                // 已知取舍：这次 HTTP 调用发生在本方法的 @Transactional 内部，会把事务拉长
                // （方法开头的事务就是从这里开始持有数据库连接的）。
                // 严格做法是把查询和关单挪到事务外再开事务，本项目未做，登记为已知优化点。
                if (!queried || trade.isExists()) {
                    alipayService.closeTrade(order.getOrderNo());
                }

                // 1. 恢复库存
                // ⚠️ 走原子 SQL，不能"查出来 +1 再整行写回"。这里是同一个丢更新 bug 的**更严重版本**：
                // 本方法上有 @Transactional，ReadView 在 selectById(orderId) 那一刻就固定了，
                // 往上还有 queryTrade + closeTrade 两次支付宝 HTTP（约 0.8s），
                // 等下面 selectById 菜品时读到的是更早的快照，而 updateById 是盲写字面量 ⇒
                // 与用户主动取消（TOrderServiceImpl#restoreStock）并发时会互相覆盖。
                // 这两条路径本来就存在 TOCTOU（秒杀巡检的判据 C 专门盯它），并发取消同一单时库存只涨一次。
                LambdaQueryWrapper<TOrderDetail> detailWrapper = new LambdaQueryWrapper<>();
                detailWrapper.eq(TOrderDetail::getOrderId, orderId);
                List<TOrderDetail> details = tOrderDetailMapper.selectList(detailWrapper);
                for (TOrderDetail detail : details) {
                    tDishMapper.restoreStock(detail.getDishId(), detail.getQuantity());
                }
                // 2. 秒杀订单额外回补：Redis 秒杀库存 + 释放一人一单占位 + DB 已售 -1（取消专用回补）
                if (order.getSeckillActivityId() != null) {
                    tSeckillActivityService.compensateOnCancel(order.getSeckillActivityId(), order.getUserId());
                }
                // 3. 删除订单详情
                tOrderDetailMapper.delete(detailWrapper);
                // 4. 删除订单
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
