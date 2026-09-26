package com.dyc.ooc.mapper;

import com.dyc.ooc.domain.pojo.TOrder;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
* @author dyc
* @description 针对表【t_order(订单表)】的数据库操作Mapper
* @createDate 2026-06-15 18:44:50
* @Entity com.dyc.ooc.domain.pojo.TOrder
*/
@Mapper
public interface TOrderMapper extends BaseMapper<TOrder> {

}




