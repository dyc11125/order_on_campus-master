package com.dyc.ooc.domain.dto;

import lombok.Data;

/**
 * 投诉处理请求体
 */
@Data
public class ComplaintHandleDTO {

    /**
     * 处理结果状态：2 成立 / 3 不成立 / 4 已关闭
     */
    private Integer status;

    /**
     * 处理说明
     */
    private String handleResult;
}