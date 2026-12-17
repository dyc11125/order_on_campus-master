package com.dyc.ooc.domain.pojo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

import lombok.Data;

/**
 * 窗口表
 * @TableName t_window
 */
@TableName(value ="t_window")
@Data
public class TWindow implements Serializable {
    /**
     * 窗口ID
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 所属食堂ID
     */
    private Long canteenId;

    /**
     * 窗口名称
     */
    private String name;

    /**
     * 窗口描述
     */
    private String description;

    /**
     * 管理员用户
     */
    private Long adminId;

    /**
     * 管理员姓名（非数据库字段，关联查询填充）
     */
    @TableField(exist = false)
    private String adminName;

    /**
     * 窗口图片
     */
    private String image;

    /**
     * 状态 1-营业 0-歇业
     */
    private Integer status;

    /**
     * 排序序号
     */
    private Integer sortOrder;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;

    /**
     * 档口评分（非数据库字段，来自最新一天的评分快照，列表批量回填）
     */
    @TableField(exist = false)
    private BigDecimal score;

    /**
     * 评分条数（非数据库字段，来自最新一天的评分快照）
     */
    @TableField(exist = false)
    private Integer ratingCount;

    @TableField(exist = false)
    private static final long serialVersionUID = 1L;
}