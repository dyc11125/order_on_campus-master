package com.dyc.ooc.domain.vo;

import lombok.Data;

/**
 * 支付状态同步结果
 * <p>
 * 「主动查询兜底」接口（{@code POST /api/v1/pay/alipay/{orderId}/sync}）的响应体。
 * 回跳页 {@code PayResult.vue} 拿它决定显示"支付成功"还是"未完成支付"。
 * <p>
 * 这里报的是 <b>本地订单的最终状态</b>，不是支付宝返回的原始状态——
 * 因为查询到"已支付"之后还要经过落库，落库才是对业务有意义的结论。
 *
 * @see com.dyc.ooc.controller.PaymentController
 */
@Data
public class PaySyncVO {

    /** 订单ID */
    private Long orderId;

    /** 订单编号（前端展示用；付款页跳回来时也从这里核对单号） */
    private String orderNo;

    /**
     * 是否已支付成功
     * <p>
     * 由本地订单状态推导（1-待制作 / 2-制作完成 / 3-已取餐 都算已支付），
     * 而不是直接取支付宝的交易状态——两者不一致时以本地为准，本地才是账。
     */
    private boolean paid;

    /** 本地订单状态：0-待支付 1-待制作 2-制作完成 3-已取餐 4-已取消 */
    private Integer orderStatus;
}