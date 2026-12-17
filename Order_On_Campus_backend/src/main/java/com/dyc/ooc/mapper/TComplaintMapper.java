package com.dyc.ooc.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.dyc.ooc.domain.pojo.TComplaint;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 投诉工单 Mapper
 */
@Mapper
public interface TComplaintMapper extends BaseMapper<TComplaint> {

    /**
     * 统计指定窗口自 since 起「成立」的投诉数，以及其中食品安全类数量。
     * 返回 keys：validCnt / foodCnt（都为 0 时也会返回一行）。
     */
    @Select("""
            SELECT COUNT(*) AS validCnt,
                   COALESCE(SUM(CASE WHEN type = 'food_safety' THEN 1 ELSE 0 END), 0) AS foodCnt
            FROM t_complaint
            WHERE window_id = #{windowId} AND status = 2 AND create_time >= #{since}
            """)
    Map<String, Object> selectValidStatsSince(@Param("windowId") Long windowId,
                                             @Param("since") LocalDateTime since);

    /**
     * 指定窗口自 since 起已处理工单的平均处理时长（小时）。
     * 没有已处理工单时返回 null（信任卡按「缺数据返回 null」处理）。
     */
    @Select("""
            SELECT AVG(TIMESTAMPDIFF(MINUTE, create_time, handle_time)) / 60.0
            FROM t_complaint
            WHERE window_id = #{windowId} AND handle_time IS NOT NULL AND create_time >= #{since}
            """)
    Double selectAvgHandleHoursSince(@Param("windowId") Long windowId,
                                     @Param("since") LocalDateTime since);
}