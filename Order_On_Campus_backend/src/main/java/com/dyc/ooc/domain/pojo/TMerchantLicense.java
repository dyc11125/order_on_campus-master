package com.dyc.ooc.domain.pojo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDate;

/**
 * 商户资质（仅展示，不做审核流）
 * @TableName t_merchant_license
 */
@TableName(value = "t_merchant_license")
@Data
public class TMerchantLicense implements Serializable {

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
     * 食品经营许可证号
     */
    private String licenseNo;

    /**
     * 有效期至
     */
    private LocalDate expireDate;

    /**
     * 0未核验 1已核验
     */
    private Integer verified;

    @TableField(exist = false)
    private static final long serialVersionUID = 1L;
}