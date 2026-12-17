package com.dyc.ooc.service;

import com.dyc.ooc.domain.vo.PrepSuggestionVO;

import java.time.LocalDate;

/**
 * 备餐建议助手（平台化一期第 4 步）
 */
public interface PrepSuggestionService {

    /**
     * 生成指定窗口在 date 当天的备餐建议。
     *
     * @param windowId 窗口ID
     * @param date     建议服务的日期（取该日之前 28 天的数据，不含当日）
     * @return 建议量与模型建议；模型失败时 degraded=true，数值仍然返回
     */
    PrepSuggestionVO suggest(Long windowId, LocalDate date);
}