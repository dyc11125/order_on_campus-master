package com.dyc.ooc.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.dyc.ooc.domain.pojo.TRankingSnapshot;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 榜单快照 Mapper
 */
@Mapper
public interface TRankingSnapshotMapper extends BaseMapper<TRankingSnapshot> {

    /**
     * 按（周期, 范围, 范围ID）删除整组快照，供"先删后插"的幂等重建使用。
     * global 的 scopeId 固定传 0。
     */
    @Delete("DELETE FROM t_ranking_snapshot " +
            "WHERE period_key = #{periodKey} AND scope = #{scope} AND scope_id = #{scopeId}")
    int deletePeriodScope(@Param("periodKey") String periodKey,
                          @Param("scope") String scope,
                          @Param("scopeId") Long scopeId);
}