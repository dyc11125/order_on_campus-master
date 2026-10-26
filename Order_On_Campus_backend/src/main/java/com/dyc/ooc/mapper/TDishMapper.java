package com.dyc.ooc.mapper;

import com.dyc.ooc.domain.pojo.TDish;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/**
* @author dyc
* @description 针对表【t_dish(菜品表)】的数据库操作Mapper
* @createDate 2026-06-15 18:44:49
* @Entity com.dyc.ooc.domain.pojo.TDish
*/
@Mapper
public interface TDishMapper extends BaseMapper<TDish> {

    /**
     * 原子化扣减库存（防超卖）
     * 仅在库存充足时扣减，返回受影响的行数
     */
    @Update("UPDATE t_dish SET stock = stock - #{quantity}, sales = sales + #{quantity} " +
            "WHERE id = #{dishId} AND stock >= #{quantity}")
    int reduceStock(@Param("dishId") Long dishId, @Param("quantity") int quantity);

    /**
     * 原子化归还库存（订单取消时回滚）
     * <p>
     * 必须走 SQL 自增自减，不能"查出来 +1 再整行写回"（见 TOrderServiceImpl#restoreStock 的说明）。
     * 返回受影响的行数（菜品不存在时为 0，不抛异常）。
     */
    @Update("UPDATE t_dish SET stock = stock + #{quantity}, sales = sales - #{quantity} " +
            "WHERE id = #{dishId}")
    int restoreStock(@Param("dishId") Long dishId, @Param("quantity") int quantity);
}




