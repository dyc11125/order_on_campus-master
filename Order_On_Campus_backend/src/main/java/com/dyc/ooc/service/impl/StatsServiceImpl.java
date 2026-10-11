package com.dyc.ooc.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.dyc.ooc.domain.vo.DailyRevenueVO;
import com.dyc.ooc.domain.vo.OverviewStatsVO;
import com.dyc.ooc.domain.vo.WindowStatsVO;
import com.dyc.ooc.domain.pojo.TDish;
import com.dyc.ooc.domain.pojo.TEvaluation;
import com.dyc.ooc.domain.pojo.TOrder;
import com.dyc.ooc.domain.pojo.TWindow;
import com.dyc.ooc.mapper.*;
import com.dyc.ooc.service.StatsService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 数据统计服务实现
 */
@Service
public class StatsServiceImpl implements StatsService {

    @Autowired
    private TOrderMapper tOrderMapper;

    @Autowired
    private TDishMapper tDishMapper;

    @Autowired
    private TUserMapper tUserMapper;

    @Autowired
    private TCanteenMapper tCanteenMapper;

    @Autowired
    private TWindowMapper tWindowMapper;

    @Autowired
    private TEvaluationMapper tEvaluationMapper;

    @Override
    @Cacheable(cacheNames = "stats", key = "'window:' + #windowId + ':' + #dateStr")
    public WindowStatsVO getWindowStats(Long windowId, String dateStr) {
        if (dateStr == null || dateStr.isEmpty()) {
            dateStr = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE);
        }

        WindowStatsVO vo = new WindowStatsVO();

        // 1. 今日订单数和营业额
        QueryWrapper<TOrder> todayWrapper = new QueryWrapper<>();
        todayWrapper.eq("window_id", windowId);
        todayWrapper.apply("DATE(create_time) = {0}", dateStr);
        List<TOrder> todayOrders = tOrderMapper.selectList(todayWrapper);

        vo.setTodayOrderCount((long) todayOrders.size());
        vo.setTodayTotalAmount(todayOrders.stream()
                .map(TOrder::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add));

        // 2. 待处理订单数（status=1 待制作）
        LambdaQueryWrapper<TOrder> pendingWrapper = new LambdaQueryWrapper<>();
        pendingWrapper.eq(TOrder::getWindowId, windowId);
        pendingWrapper.eq(TOrder::getStatus, 1);
        vo.setPendingOrders(tOrderMapper.selectCount(pendingWrapper));

        // 3. 热销菜品 Top5
        LambdaQueryWrapper<TDish> dishWrapper = new LambdaQueryWrapper<>();
        dishWrapper.eq(TDish::getWindowId, windowId);
        dishWrapper.orderByDesc(TDish::getSales);
        dishWrapper.last("LIMIT 5");
        List<TDish> topDishes = tDishMapper.selectList(dishWrapper);
        vo.setTopDishes(topDishes.stream().map(d -> {
            WindowStatsVO.TopDish td = new WindowStatsVO.TopDish();
            td.setName(d.getName());
            td.setSales(d.getSales());
            return td;
        }).collect(Collectors.toList()));

        // 4. 取餐时段分布
        QueryWrapper<TOrder> slotWrapper = new QueryWrapper<>();
        slotWrapper.select("pickup_time_slot as slot, COUNT(*) as count");
        slotWrapper.eq("window_id", windowId);
        slotWrapper.apply("DATE(create_time) = {0}", dateStr);
        slotWrapper.groupBy("pickup_time_slot");
        slotWrapper.orderByAsc("slot");
        List<Map<String, Object>> slotMaps = tOrderMapper.selectMaps(slotWrapper);
        vo.setTimeSlotDistribution(slotMaps.stream().map(m -> {
            WindowStatsVO.TimeSlotDistribution tsd = new WindowStatsVO.TimeSlotDistribution();
            tsd.setSlot((String) m.get("slot"));
            tsd.setCount(((Number) m.get("count")).intValue());
            return tsd;
        }).collect(Collectors.toList()));

        // 5. 近7天订单趋势
        QueryWrapper<TOrder> trendWrapper = new QueryWrapper<>();
        trendWrapper.select("DATE(create_time) as date, COUNT(*) as count");
        trendWrapper.eq("window_id", windowId);
        trendWrapper.apply("create_time >= DATE_SUB(CURDATE(), INTERVAL 7 DAY)");
        trendWrapper.groupBy("DATE(create_time)");
        trendWrapper.orderByAsc("date");
        List<Map<String, Object>> trendMaps = tOrderMapper.selectMaps(trendWrapper);
        // 填充7天数据（没有订单的日期补0）
        Map<String, Integer> trendMap = new LinkedHashMap<>();
        for (int i = 6; i >= 0; i--) {
            String date = LocalDate.now().minusDays(i).format(DateTimeFormatter.ofPattern("MM-dd"));
            trendMap.put(date, 0);
        }
        for (Map<String, Object> m : trendMaps) {
            String dateStr2 = m.get("date").toString();
            String key = dateStr2.length() > 5 ? dateStr2.substring(5) : dateStr2;
            trendMap.put(key, ((Number) m.get("count")).intValue());
        }
        vo.setWeeklyTrend(trendMap.entrySet().stream().map(e -> {
            WindowStatsVO.DailyTrend dt = new WindowStatsVO.DailyTrend();
            dt.setDate(e.getKey());
            dt.setCount(e.getValue());
            return dt;
        }).collect(Collectors.toList()));

        return vo;
    }

    @Override
    @Cacheable(cacheNames = "stats", key = "'overview'")
    public OverviewStatsVO getOverviewStats() {
        OverviewStatsVO vo = new OverviewStatsVO();

        // 1. 用户总数
        vo.setTotalUsers(tUserMapper.selectCount(null));

        // 2. 食堂总数
        vo.setTotalCanteens(tCanteenMapper.selectCount(null));

        // 3. 窗口总数
        vo.setTotalWindows(tWindowMapper.selectCount(null));

        // 4. 历史总订单数
        vo.setTotalOrders(tOrderMapper.selectCount(null));

        // 5. 今日订单数
        QueryWrapper<TOrder> todayWrapper = new QueryWrapper<>();
        todayWrapper.apply("DATE(create_time) = CURDATE()");
        vo.setTodayOrders(tOrderMapper.selectCount(todayWrapper));

        // 6. 平均订单金额
        List<TOrder> allOrders = tOrderMapper.selectList(null);
        BigDecimal avgAmount = BigDecimal.ZERO;
        if (!allOrders.isEmpty()) {
            BigDecimal sum = allOrders.stream()
                    .map(TOrder::getTotalAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            avgAmount = sum.divide(BigDecimal.valueOf(allOrders.size()), 2, RoundingMode.HALF_UP);
        }
        vo.setAvgOrderAmount(avgAmount);

        // 7. 窗口评分排行
        QueryWrapper<TEvaluation> ratingWrapper = new QueryWrapper<>();
        ratingWrapper.select("window_id, ROUND(AVG(rating), 1) as avg_rating, COUNT(*) as order_count");
        ratingWrapper.groupBy("window_id");
        ratingWrapper.orderByDesc("avg_rating");
        List<Map<String, Object>> ratingMaps = tEvaluationMapper.selectMaps(ratingWrapper);

        List<Long> windowIds = ratingMaps.stream()
                .map(m -> ((Number) m.get("window_id")).longValue())
                .collect(Collectors.toList());
        Map<Long, String> windowNameMap = new HashMap<>();
        if (!windowIds.isEmpty()) {
            List<TWindow> windows = tWindowMapper.selectBatchIds(windowIds);
            for (TWindow w : windows) {
                windowNameMap.put(w.getId(), w.getName());
            }
        }

        vo.setWindowRatingRanking(ratingMaps.stream().map(m -> {
            OverviewStatsVO.WindowRanking wr = new OverviewStatsVO.WindowRanking();
            Long wid = ((Number) m.get("window_id")).longValue();
            wr.setWindowName(windowNameMap.getOrDefault(wid, "未知窗口"));
            wr.setAvgRating(((Number) m.get("avg_rating")).doubleValue());
            wr.setOrderCount(((Number) m.get("order_count")).intValue());
            return wr;
        }).collect(Collectors.toList()));

        return vo;
    }

    @Override
    @Cacheable(cacheNames = "stats", key = "'revenue:' + #year + ':' + #month")
    public List<DailyRevenueVO> getDailyRevenue(int year, int month) {
        LocalDate monthStart = LocalDate.of(year, month, 1);
        LocalDate monthEnd = monthStart.plusMonths(1); // 下月1号，开区间

        // 营业额口径：已支付订单（pay_time 非空）按支付日期求和
        QueryWrapper<TOrder> revWrapper = new QueryWrapper<>();
        revWrapper.select("DATE(pay_time) as date, SUM(total_amount) as revenue");
        revWrapper.isNotNull("pay_time");
        revWrapper.ge("pay_time", monthStart);
        revWrapper.lt("pay_time", monthEnd);
        revWrapper.groupBy("DATE(pay_time)");
        revWrapper.orderByAsc("date");
        List<Map<String, Object>> revMaps = tOrderMapper.selectMaps(revWrapper);

        // 按天填充，无营业额日期补 0
        Map<String, BigDecimal> revMap = new LinkedHashMap<>();
        for (LocalDate d = monthStart; d.isBefore(monthEnd); d = d.plusDays(1)) {
            revMap.put(d.format(DateTimeFormatter.ofPattern("MM-dd")), BigDecimal.ZERO);
        }
        for (Map<String, Object> m : revMaps) {
            String raw = m.get("date").toString();
            String key = raw.length() > 5 ? raw.substring(5) : raw;
            revMap.put(key, new BigDecimal(m.get("revenue").toString()).setScale(2, RoundingMode.HALF_UP));
        }

        return revMap.entrySet().stream().map(e -> {
            DailyRevenueVO vo = new DailyRevenueVO();
            vo.setDate(e.getKey());
            vo.setRevenue(e.getValue());
            return vo;
        }).collect(Collectors.toList());
    }
}
