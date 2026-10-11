package com.dyc.ooc.mapper;

import com.dyc.ooc.domain.pojo.TSeckillActivity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/**
* @author dyc
* @description 针对表【t_seckill_activity(秒杀活动表)】的数据库操作Mapper
* @Entity com.dyc.ooc.domain.pojo.TSeckillActivity
*/
@Mapper
public interface TSeckillActivityMapper extends BaseMapper<TSeckillActivity> {

    /**
     * 已售 +1（秒杀订单落库成功时调用，与订单插入同一事务）
     */
    @Update("UPDATE t_seckill_activity SET sold = sold + 1 WHERE id = #{id}")
    int incrSold(@Param("id") Long id);

    /**
     * 已售 -1（回补时调用，GREATEST 兜底不为负）
     */
    @Update("UPDATE t_seckill_activity SET sold = GREATEST(sold - 1, 0) WHERE id = #{id}")
    int decrSold(@Param("id") Long id);
}
