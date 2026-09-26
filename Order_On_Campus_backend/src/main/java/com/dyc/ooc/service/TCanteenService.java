package com.dyc.ooc.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dyc.ooc.domain.pojo.TCanteen;
import com.baomidou.mybatisplus.extension.service.IService;

/**
* @author dyc
* @description 针对表【t_canteen(食堂表)】的数据库操作Service
* @createDate 2026-06-15 18:44:49
*/
public interface TCanteenService extends IService<TCanteen> {

    Page<TCanteen> getCanteensStatusIsTrue(Integer status, Integer current, Integer size);

    boolean updateByIdd(TCanteen tCanteen);
}
