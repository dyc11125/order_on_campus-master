package com.dyc.ooc.service.impl;

import cn.dev33.satoken.secure.BCrypt;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.dyc.ooc.domain.pojo.TUser;
import com.dyc.ooc.service.TUserService;
import com.dyc.ooc.mapper.TUserMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
* @author dyc
* @description 针对表【t_user(用户表)】的数据库操作Service实现
* @createDate 2026-06-15 18:44:50
*/
@Service
public class TUserServiceImpl extends ServiceImpl<TUserMapper, TUser>
    implements TUserService{

    @Autowired
    private TUserMapper tUserMapper;

    /**
     * 学生注册
     * @param tUser
     * @return
     */
    @Override
    public int addStudent(TUser tUser) {
        // 校验角色，默认 student
        String role = tUser.getRole();
        if (role == null || (!"student".equals(role) && !"canteen_admin".equals(role) && !"system_admin".equals(role))) {
            tUser.setRole("student");
        }
        tUser.setStatus(1);
        String hashpw = BCrypt.hashpw(tUser.getPassword());
        tUser.setPassword(hashpw);
        tUser.setCreateTime(LocalDateTime.now());
        tUser.setUpdateTime(LocalDateTime.now());
        return tUserMapper.insert(tUser);
    }

    /**
     * 查询用户是否存在
     * @param username
     * @return
     */
    @Override
    public TUser listByUsername(String username) {
        LambdaQueryWrapper<TUser> userLambdaQueryWrapper = new LambdaQueryWrapper<>();
        LambdaQueryWrapper<TUser> eq = userLambdaQueryWrapper.eq(TUser::getUsername, username);
        return tUserMapper.selectOne(eq);
    }

    /**
     * 根据用户id查询用户
     * @param userId
     * @return
     */
    @Override
    public TUser listByUserId(String userId) {
        LambdaQueryWrapper<TUser> tUserLambdaQueryWrapper = new LambdaQueryWrapper<>();
        LambdaQueryWrapper<TUser> eq = tUserLambdaQueryWrapper.eq(TUser::getUserId, userId);
        TUser tUser = tUserMapper.selectOne(eq);
        if (tUser == null) {
            return null;
        }
        tUser.setCreateTime(null);
        tUser.setUpdateTime(null);
        tUser.setPhone(null);
        return tUser;
    }

    /**
     * 根据userid查询用户
     * @param id
     * @return
     */
    @Override
    public TUser getByUserId(Long id) {
        LambdaQueryWrapper<TUser> tUserLambdaQueryWrapper = new LambdaQueryWrapper<>();
        tUserLambdaQueryWrapper.eq(TUser::getUserId, id);
        return tUserMapper.selectOne(tUserLambdaQueryWrapper);
    }


}




