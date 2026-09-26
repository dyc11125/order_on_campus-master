package com.dyc.ooc.domain.vo;

import lombok.Data;
import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

/**
 * 订单提交响应视图对象
 */
@Data
public class OrderSubmitVO {
    private Long orderId;
    private String orderNo;
    private String pickupNo;
    private BigDecimal totalAmount;
    private Integer status;
    private String statusText;
    private String pickupTimeSlot;
    private Date createTime;
    private Date payExpireTime;
    private String windowName;
    private List<OrderItemInfo> items;

    @Data
    public static class OrderItemInfo {
        private String dishName;
        private Integer quantity;
        private BigDecimal subtotal;

        public OrderItemInfo() {}

        public OrderItemInfo(String dishName, Integer quantity, BigDecimal subtotal) {
            this.dishName = dishName;
            this.quantity = quantity;
            this.subtotal = subtotal;
        }
    }
}

