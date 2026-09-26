package com.dyc.ooc.domain.vo;

import lombok.Data;
import java.util.Date;
import java.util.List;

/**
 * 评价视图对象 — 单条评价信息（含评价人姓名、关联订单菜品）
 */
@Data
public class EvaluationVO {
    private Long id;
    private Long orderId;
    private String orderNo;
    private String userName;
    private Integer rating;
    private String content;
    private String reply;
    private Date createTime;
    /** 关联订单的菜品名列表，无订单则为空 */
    private List<String> orderItems;
}
