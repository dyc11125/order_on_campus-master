package com.dyc.ooc.domain.pojo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 投诉工单表
 * @TableName t_complaint
 */
@TableName(value = "t_complaint")
@Data
public class TComplaint implements Serializable {

    /**
     * 主键
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 关联订单，可为空
     */
    private Long orderId;

    /**
     * 投诉学生ID
     */
    private Long userId;

    /**
     * 被投诉窗口ID
     */
    private Long windowId;

    /**
     * food_safety/quality/timeout/service
     */
    private String type;

    /**
     * 投诉内容
     */
    private String content;

    /**
     * 图片地址，逗号分隔
     */
    private String images;

    /**
     * 0待处理 1处理中 2成立 3不成立 4已关闭
     */
    private Integer status;

    /**
     * 处理人ID
     */
    private Long handlerId;

    /**
     * 处理结果
     */
    private String handleResult;

    /**
     * 处理时间
     */
    private LocalDateTime handleTime;

    /**
     * 提交时间
     */
    private LocalDateTime createTime;

    /**
     * 窗口名称（非数据库字段，列表展示用）
     */
    @TableField(exist = false)
    private String windowName;

    @TableField(exist = false)
    private static final long serialVersionUID = 1L;
}