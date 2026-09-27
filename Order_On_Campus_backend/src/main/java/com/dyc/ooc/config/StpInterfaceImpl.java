package com.dyc.ooc.config;

import cn.dev33.satoken.stp.StpInterface;
import com.dyc.ooc.domain.pojo.TUser;
import com.dyc.ooc.service.TUserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Sa-Token 角色/权限数据源：从数据库读取用户角色
 * 没有这个实现，@SaCheckRole 永远报"无此角色"
 */
@Component
public class StpInterfaceImpl implements StpInterface {

    @Autowired
    private TUserService tUserService;

    @Override
    public List<String> getPermissionList(Object loginId, String loginType) {
        // 当前权限设计只用角色，不用细粒度权限点
        return new ArrayList<>();
    }

    @Override
    public List<String> getRoleList(Object loginId, String loginType) {
        TUser user = tUserService.getById(Long.valueOf(loginId.toString()));
        if (user == null || user.getRole() == null) {
            return new ArrayList<>();
        }
        return Collections.singletonList(user.getRole());
    }
}
