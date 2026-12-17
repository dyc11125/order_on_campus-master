package com.dyc.ooc.domain.pojo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 榜单快照表
 * @TableName t_ranking_snapshot
 */
@TableName(value = "t_ranking_snapshot")
@Data
public class TRankingSnapshot implements Serializable {

    /**
     * 主键
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 周期键，如 2026-W51（ISO 周）
     */
    private String periodKey;

    /**
     * global / canteen
     */
    private String scope;

    /**
     * 食堂ID；global 固定 0（不用 NULL，否则唯一键与 DELETE 都失效）
     */
    private Long scopeId;

    /**
     * 窗口ID
     */
    private Long windowId;

    /**
     * 真实名次 1-10（展示顺序在接口层另算）
     */
    private Integer rankNo;

    /**
     * 快照分数
     */
    private BigDecimal score;

    /**
     * 生成时间
     */
    private LocalDateTime createTime;

    @TableField(exist = false)
    private static final long serialVersionUID = 1L;
}