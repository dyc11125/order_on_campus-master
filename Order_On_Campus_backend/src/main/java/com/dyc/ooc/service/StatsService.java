package com.dyc.ooc.service;

import com.dyc.ooc.domain.vo.OverviewStatsVO;
import com.dyc.ooc.domain.vo.WindowStatsVO;

/**
 * 数据统计服务接口
 */
public interface StatsService {

    /**
     * 获取窗口统计数据（食堂管理员）
     * @param windowId 窗口ID
     * @param date 统计日期（可选，默认今天）
     * @return 窗口统计VO
     */
    WindowStatsVO getWindowStats(Long windowId, String date);

    /**
     * 获取全局统计数据（系统管理员）
     * @return 全局统计VO
     */
    OverviewStatsVO getOverviewStats();
}
