package com.dyc.ooc.service;

import com.dyc.ooc.domain.pojo.TWindow;
import com.baomidou.mybatisplus.extension.service.IService;

import java.util.List;

/**
* @author dyc
* @description 针对表【t_window(窗口表)】的数据库操作Service
* @createDate 2026-06-15 18:44:50
*/
public interface TWindowService extends IService<TWindow> {

    int addWindowInfo(TWindow tWindow);

    List<TWindow> listById(Long canteenId);

    int assignAdmin(Long windowId, Long adminId);
}
