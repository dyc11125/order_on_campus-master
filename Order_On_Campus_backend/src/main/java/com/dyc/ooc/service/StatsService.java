package com.dyc.ooc.service;

import com.dyc.ooc.domain.vo.DailyRevenueVO;
import com.dyc.ooc.domain.vo.OverviewStatsVO;
import com.dyc.ooc.domain.vo.WindowStatsVO;

import java.util.List;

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

    /**
     * 获取指定月份的每日营业额（系统管理员）
     * @param year 年份
     * @param month 月份 1-12
     * @return 该月每天营业额（未产生营业额的日期补 0）
     */
    List<DailyRevenueVO> getDailyRevenue(int year, int month);
}
