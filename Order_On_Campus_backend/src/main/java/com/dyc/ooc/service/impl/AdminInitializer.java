package com.dyc.ooc.service.impl;

import com.dyc.ooc.domain.pojo.TCanteen;
import com.dyc.ooc.domain.pojo.TUser;
import com.dyc.ooc.mapper.TCanteenMapper;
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

    @Autowired
    private TCanteenMapper tCanteenMapper;

    public void adminInit() {
        // 幂等判断用登录工号 user_id（业务登录键），username 可在管理页被改名，不能作为判断依据
        TUser existing = tUserService.listByUserId("1021");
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
        // 幂等判断用登录工号 user_id（业务登录键），username 可在管理页被改名，不能作为判断依据
        TUser admin = tUserService.listByUserId("1020");
        if (admin == null) {
            admin = new TUser();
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
                return;
            }
        }
        // 绑定第一食堂（id=1）给该食堂管理员，保证登录后能看到数据（幂等，每次启动执行）
        bindCanteen(admin.getId(), 1L);
    }

    /**
     * 把指定食堂的 admin_id 绑定给食堂管理员（幂等）
     */
    private void bindCanteen(Long adminUserId, Long canteenId) {
        TCanteen canteen = tCanteenMapper.selectById(canteenId);
        if (canteen == null) {
            log.warn("食堂不存在，跳过管理员绑定: canteenId={}", canteenId);
            return;
        }
        if (!adminUserId.equals(canteen.getAdminId())) {
            canteen.setAdminId(adminUserId);
            tCanteenMapper.updateById(canteen);
            log.info("食堂 {} 已绑定食堂管理员用户ID {}", canteen.getName(), adminUserId);
        }
    }
}