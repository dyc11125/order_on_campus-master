package com.dyc.ooc.service.impl;

import com.dyc.ooc.domain.pojo.TUser;
import com.dyc.ooc.service.TUserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;


@Slf4j
@Service
public class AdminInitializer{

    @Autowired
    private TUserService tUserService;

    public void adminInit() {
        TUser existing = tUserService.listByUsername("admin");
        if (existing != null) {
            log.info("管理员账号已存在，跳过初始化");
            return;
        }
        TUser admin = new TUser();
        admin.setUserId("1021");
        admin.setUsername("admin");
        admin.setPassword("admin123");
        admin.setRealName("张华");
        admin.setAvatar("https://pic.616pic.com/ys_img/00/36/40/XVvhSRib3X.jpg");
        admin.setRole("system_admin");
        admin.setStatus(1);
        admin.setCreateTime(LocalDateTime.now());
        admin.setUpdateTime(LocalDateTime.now());

        int result = tUserService.addStudent(admin);
        if (result > 0) {
            log.info("管理员账号初始化成功，账号: 1021，密码: admin123");
        } else {
            log.error("管理员账号初始化失败！");
        }
    }

    public void canteenAdminInit() {
        TUser existing = tUserService.listByUsername("canteen-admin");
        if (existing != null) {
            log.info("食堂管理员账号已存在，跳过初始化");
            return;
        }
        TUser admin = new TUser();
        admin.setUserId("1020");
        admin.setUsername("canteen-admin");
        admin.setPassword("admin123");
        admin.setRealName("小马");
        admin.setAvatar("https://pic.616pic.com/ys_img/00/36/40/XVvhSRib3X.jpg");
        admin.setRole("canteen_admin");
        admin.setStatus(1);
        admin.setCreateTime(LocalDateTime.now());
        admin.setUpdateTime(LocalDateTime.now());

        int result = tUserService.addStudent(admin);
        if (result > 0) {
            log.info("食堂管理员账号初始化成功，账号: 1020，密码: admin123");
        } else {
            log.error("食堂管理员账号初始化失败！");
        }
    }
}