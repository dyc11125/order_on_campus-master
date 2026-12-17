package com.dyc.ooc.util;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;

/**
 * 取餐时段解析器。
 * <p>
 * {@code t_order.pickup_time_slot} 是 varchar，样例 {@code "11:30-12:00"}。
 * 准时率统计需要把时段换成"结束时刻"再和实际取餐时间比较。
 * <p>
 * 边界约定（宁可返回 null 计入"不计"，也不要抛异常污染统计）：
 * <ul>
 *   <li>null / 空白 / 非法格式 / 缺少横线 → null；</li>
 *   <li>起止时间相同 → null（不是一个有效时段）；</li>
 *   <li>结束早于开始（如 22:00-01:00）→ 结束时刻按次日算。</li>
 * </ul>
 */
public final class SlotParser {

    private static final DateTimeFormatter HH_MM =
            DateTimeFormatter.ofPattern("HH:mm").withResolverStyle(ResolverStyle.STRICT);

    private SlotParser() {
    }

    /**
     * @param slot 形如 "11:30-12:00"
     * @param date 订单所属日期
     * @return 时段结束时刻；无法解析时返回 null
     */
    public static LocalDateTime parseEnd(String slot, LocalDate date) {
        if (slot == null || date == null) {
            return null;
        }
        String text = slot.trim();
        int dash = text.indexOf('-');
        if (dash <= 0 || dash == text.length() - 1) {
            return null;
        }
        String startText = text.substring(0, dash).trim();
        String endText = text.substring(dash + 1).trim();
        try {
            LocalTime start = LocalTime.parse(startText, HH_MM);
            LocalTime end = LocalTime.parse(endText, HH_MM);
            if (start.equals(end)) {
                return null;
            }
            LocalDateTime endDateTime = LocalDateTime.of(date, end);
            if (end.isBefore(start)) {
                endDateTime = endDateTime.plusDays(1);
            }
            return endDateTime;
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}