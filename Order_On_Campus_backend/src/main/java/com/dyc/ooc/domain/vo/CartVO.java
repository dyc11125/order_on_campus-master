package com.dyc.ooc.domain.vo;

import lombok.Data;
import java.math.BigDecimal;
import java.util.List;

/**
 * 购物车视图对象 — 包含菜品信息、窗口名、总价汇总
 */
@Data
public class CartVO {
    private List<CartItem> items;
    private BigDecimal totalAmount;
    private Integer itemCount;

    @Data
    public static class CartItem {
        private Long id;
        private Long dishId;
        private String dishName;
        private String dishImage;
        private BigDecimal dishPrice;
        private Long windowId;
        private String windowName;
        private Integer quantity;
        private BigDecimal subtotal;
    }
}
