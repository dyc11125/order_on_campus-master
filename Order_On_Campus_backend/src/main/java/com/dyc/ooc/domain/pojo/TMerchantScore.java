package com.dyc.ooc.domain.pojo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 商户评分快照表
 * @TableName t_merchant_score
 */
@TableName(value = "t_merchant_score")
@Data
public class TMerchantScore implements Serializable {

    /**
     * 主键
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 窗口ID
     */
    private Long windowId;

    /**
     * 业务日期
     */
    private LocalDate bizDate;

    /**
     * 贝叶斯分 0-5
     */
    private BigDecimal bayesScore;

    /**
     * 最终分 = 贝叶斯 + 准时率 + 惩罚（第 1 步先等于 bayes）
     */
    private BigDecimal finalScore;

    /**
     * 计入的评价条数（按订单去重后）
     */
    private Integer ratingCount;

    /**
     * 近30天准时率 0-1，第 1 步先留空
     */
    private BigDecimal ontimeRate;

    /**
     * 惩罚系数 0-1
     */
    private BigDecimal penalty;

    /**
     * 计算时间
     */
    private LocalDateTime calcTime;

    @TableField(exist = false)
    private static final long serialVersionUID = 1L;
}