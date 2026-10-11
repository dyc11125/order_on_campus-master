package com.dyc.ooc.domain.vo;

import lombok.Data;
import java.math.BigDecimal;
import java.util.Date;

/**
 * 订单列表视图对象 — 关联了用户姓名和窗口名称
 */
@Data
public class OrderListVO {
    private Long orderId;
    private String orderNo;
    private String pickupNo;
    /** 秒杀活动ID（普通订单为 null，前端据此打「秒杀」标签） */
    private Long seckillActivityId;
    private String studentName;
    private String windowName;
    private BigDecimal totalAmount;
    private Integer status;
    private String statusText;
    private String pickupTimeSlot;
    private Date createTime;
    private Date acceptTime;
    private Date payExpireTime;
}
