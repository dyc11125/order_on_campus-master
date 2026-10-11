package com.dyc.ooc.domain.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 秒杀活动展示 VO（活动列表接口返回）
 * <p>
 * remaining 来自 Redis 实时库存（预热后），未预热时回退 DB 口径；
 * 附带毫秒时间戳供前端倒计时（避免时区/格式解析差异）。
 */
@Data
public class SeckillActivityVO {

    private Long id;

    /** 活动名称 */
    private String name;

    private Long dishId;

    /** 菜品名称 */
    private String dishName;

    /** 菜品图片 */
    private String dishImage;

    /** 所属窗口ID */
    private Long windowId;

    /** 原价 */
    private BigDecimal originalPrice;

    /** 秒杀价 */
    private BigDecimal seckillPrice;

    /** 活动总库存 */
    private Integer seckillStock;

    /** 已抢数量（DB） */
    private Integer sold;

    /** 实时剩余库存（Redis 优先，未预热回退 DB） */
    private Integer remaining;

    /** 是否已预热（Redis 库存 key 存在即视为已预热，预热幂等且一次即可） */
    private Boolean preheated;

    /** 当前登录用户是否已抢过该活动（查 Redis 一人一单占位 key；游客恒 false） */
    private Boolean joined;

    /** 状态 1-启用 0-停用 */
    private Integer status;

    /** 状态文本：未开始 / 进行中 / 已结束 / 已停用 */
    private String statusText;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    /** 开抢时间戳（毫秒） */
    private Long startTimeMillis;

    /** 结束时间戳（毫秒） */
    private Long endTimeMillis;

    /** 服务器当前时间戳（毫秒），前端倒计时以它校准 */
    private Long serverTimeMillis;
}
