package com.dyc.ooc.domain.vo;

import lombok.Data;
import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

/**
 * 订单详情视图对象 — 含学生信息、窗口信息、菜品明细、状态时间线
 */
@Data
public class OrderDetailVO {
    private Long orderId;
    private String orderNo;
    private String pickupNo;
    private Integer status;
    private String statusText;
    private BigDecimal totalAmount;
    private String paymentMethod;
    private String pickupTimeSlot;
    private String remark;
    private Date payExpireTime;
    private StudentInfo studentInfo;
    private WindowInfo windowInfo;
    private List<OrderItem> items;
    private List<TimelineEntry> timeline;

    @Data
    public static class StudentInfo {
        private String name;
        private String studentId;
    }

    @Data
    public static class WindowInfo {
        private Long id;
        private String name;
        private String canteenName;
    }

    @Data
    public static class OrderItem {
        private String dishName;
        private String dishImage;
        private BigDecimal dishPrice;
        private Integer quantity;
        private BigDecimal subtotal;
    }

    @Data
    public static class TimelineEntry {
        private String time;
        private String action;
        private Integer status;
    }
}
