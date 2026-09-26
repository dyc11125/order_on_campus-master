package com.dyc.ooc.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * WebSocket 推送消息统一结构体
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WsMessageVO {
    /** 消息类型: ORDER_STATUS_UPDATE / PICKUP_REMINDER / NEW_ORDER */
    private String type;
    /** 消息体 */
    private OrderPayload data;
    /** 时间戳 */
    private Long timestamp;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OrderPayload {
        private Long orderId;
        private String orderNo;
        private String pickupNo;
        private Integer status;
        private String statusText;
        private String message;
    }
}
