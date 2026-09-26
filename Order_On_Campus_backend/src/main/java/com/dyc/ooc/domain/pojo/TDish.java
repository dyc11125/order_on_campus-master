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
 * 菜品表
 * @TableName t_dish
 */
@TableName(value ="t_dish")
@Data
public class TDish implements Serializable {
    /**
     * 菜品ID
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 所属窗口ID
     */
    private Long windowId;

    /**
     * 菜品名称
     */
    private String name;

    /**
     * 价格
     */
    private BigDecimal price;

    /**
     * 菜品图片
     */
    private String image;

    /**
     * 分类: main-主食 snack-小吃 drink-饮料
     */
    private String category;

    /**
     * 库存数量
     */
    private Integer stock;

    /**
     * 状态 1-上架 0-下架
     */
    private Integer status;

    /**
     * 已售数量
     */
    private Integer sales;

    /**
     * 菜品描述
     */
    private String description;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;

    @TableField(exist = false)
    private static final long serialVersionUID = 1L;


}