package com.dyc.ooc.service;

import com.dyc.ooc.domain.pojo.TUser;
import com.baomidou.mybatisplus.extension.service.IService;

/**
* @author dyc
* @description 针对表【t_user(用户表)】的数据库操作Service
* @createDate 2026-06-15 18:44:50
*/
public interface TUserService extends IService<TUser> {

    /**
     * 学生注册
     * @param tUser
     * @return
     */
    int addStudent(TUser tUser);

    /**
     * 查询用户
     * @param username
     * @return
     */
    TUser listByUsername(String username);

    TUser listByUserId(String userId);

    TUser getByUserId(Long id);
}
