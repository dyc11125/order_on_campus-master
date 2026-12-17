package com.dyc.ooc.controller;

import cn.dev33.satoken.secure.BCrypt;
import cn.dev33.satoken.stp.StpUtil;
import cn.dev33.satoken.util.SaResult;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dyc.ooc.domain.dto.LoginRequest;
import com.dyc.ooc.domain.pojo.TCanteen;
import com.dyc.ooc.domain.pojo.TUser;
import com.dyc.ooc.domain.pojo.TWindow;
import com.dyc.ooc.service.TCanteenService;
import com.dyc.ooc.service.TUserService;
import com.dyc.ooc.service.TWindowService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.ArrayList;
import java.util.HashMap;

@RestController
@Slf4j
@RequestMapping("/api/v1/auth")
@Tag(name = "认证管理", description = "用户注册、登录等认证相关接口")
public class SecurityController {

    @Autowired
    private TUserService tUserService;

    @Autowired
    private TWindowService tWindowService;

    @Autowired
    private TCanteenService tCanteenService;

    /**
     * 学生注册
     * @param tUser
     * @return
     */
    @PostMapping("/register")
    @Operation(summary = "用户注册", description = "新用户注册账号，提交用户信息完成注册")
    public SaResult studentRegister(@RequestBody TUser tUser){
        if (tUser == null){
            return SaResult.error("注册信息不能为空！请填写相关信息！");
        }
        // 只记录学号，不记录密码（TUser.password 已加 @ToString.Exclude）
        log.info("学生注册请求, userId={}", tUser.getUserId());
        TUser userId = tUserService.listByUserId(tUser.getUserId());

        if (userId != null){
            return SaResult.error("该学号已注册，请检查学号是否正确！");
        }

        int result =  tUserService.addStudent(tUser);
        if (result > 0) {
            TUser saved = tUserService.listByUserId(tUser.getUserId());
            saved.setPassword(null);
            saved.setUpdateTime(null);
            saved.setCreateTime(null);
            return SaResult.ok("注册成功！").set("token", StpUtil.getTokenValue()).set("role", saved.getRole()).setData(saved);
        }
        return SaResult.error("注册失败！");
    }


    /**
     * 用户登录
     * @param loginRequest 登录请求参数（学号 + 密码）
     * @return
     */
    @PostMapping("/login")
    @Operation(summary = "用户登录",description = "新用户登录账号，提交用户信息完成登录")
    public SaResult studentLogin(@RequestBody LoginRequest loginRequest){
        String userId = loginRequest.getUserId();
        String password = loginRequest.getPassword();
        log.info("学生登录，用户id为{}",userId);
        if (userId == null || userId.isEmpty() || password == null || password.isEmpty()){
            return SaResult.error("请输入学号和密码！");
        }


        if (password.length() < 6){
            return SaResult.error("密码长度不能小于6");
        }

        TUser tUser = tUserService.listByUserId(userId);
        if (tUser == null){
            return SaResult.error("未注册，请先注册！");
        }
        // 禁用账号不允许登录（踢人下线/禁用后即时生效）
        if (tUser.getStatus() != null && tUser.getStatus() == 0){
            return SaResult.error("账号已被禁用，请联系管理员");
        }
        boolean checkpw = BCrypt.checkpw(password, tUser.getPassword());
        if (!checkpw){
            return SaResult.error("学号或密码错误！");
        }


        StpUtil.login(tUser.getId()); ///登录重要逻辑方法的实现
        TUser user = tUserService.getById(tUser.getId());
        user.setPassword(null);
        SaResult result = SaResult.ok("登录成功！").set("token", StpUtil.getTokenValue()).set("role", user.getRole()).setData(user);
        // 如果是食堂管理员，查找管理的食堂和窗口
        if ("canteen_admin".equals(user.getRole())) {
            LambdaQueryWrapper<TCanteen> canteenWrapper = new LambdaQueryWrapper<>();
            canteenWrapper.eq(TCanteen::getAdminId, user.getId());
            TCanteen managedCanteen = tCanteenService.getOne(canteenWrapper);
            if (managedCanteen != null) {
                result.set("managedCanteenId", managedCanteen.getId());
                result.set("managedCanteenName", managedCanteen.getName());
                LambdaQueryWrapper<TWindow> winWrapper = new LambdaQueryWrapper<>();
                winWrapper.eq(TWindow::getCanteenId, managedCanteen.getId());
                List<TWindow> windows = tWindowService.list(winWrapper);
                List<Map<String, Object>> winList = new ArrayList<>();
                for (TWindow w : windows) {
                    Map<String, Object> wm = new HashMap<>();
                    wm.put("id", w.getId());
                    wm.put("name", w.getName());
                    winList.add(wm);
                }
                result.set("managedWindows", winList);
            } else {
                // 后备：检查是否分配了某个窗口
                LambdaQueryWrapper<TWindow> winWrapper2 = new LambdaQueryWrapper<>();
                winWrapper2.eq(TWindow::getAdminId, user.getId());
                TWindow managedWindow = tWindowService.getOne(winWrapper2);
                if (managedWindow != null) {
                    result.set("managedWindowId", managedWindow.getId());
                    result.set("managedWindowName", managedWindow.getName());
                    List<Map<String, Object>> winList = new ArrayList<>();
                    Map<String, Object> wm = new HashMap<>();
                    wm.put("id", managedWindow.getId());
                    wm.put("name", managedWindow.getName());
                    winList.add(wm);
                    result.set("managedWindows", winList);
                }
            }
        }
        return result;
    }

    /**
     * 已注册账号列表（登录页/忘记密码页学号下拉用，公开接口）
     * 可按角色过滤：学生登录页只取 student，忘记密码页取全部
     */
    @GetMapping("/accounts")
    @Operation(summary = "账号列表", description = "返回已注册账号（学号/工号、姓名、角色），可选按角色过滤，供登录相关页面下拉选择")
    public SaResult accounts(@RequestParam(required = false) String role) {
        LambdaQueryWrapper<TUser> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(role != null && !role.isEmpty(), TUser::getRole, role);
        List<TUser> users = tUserService.list(wrapper);
        List<Map<String, Object>> result = new ArrayList<>();
        for (TUser u : users) {
            Map<String, Object> m = new HashMap<>();
            m.put("userId", u.getUserId());
            m.put("username", u.getUsername());
            m.put("realName", u.getRealName());
            m.put("role", u.getRole());
            result.add(m);
        }
        return SaResult.data(result);
    }

    /**
     * 忘记密码：学号/工号 + 真实姓名验证后重置密码（公开接口）
     */
    @PostMapping("/forgot-password")
    @Operation(summary = "忘记密码", description = "通过学号/工号和真实姓名验证身份后重置密码")
    public SaResult forgotPassword(@RequestBody Map<String, String> body) {
        String userId = body.get("userId");
        String realName = body.get("realName");
        String newPassword = body.get("newPassword");
        if (userId == null || userId.isEmpty() || realName == null || realName.isEmpty()) {
            return SaResult.error("请填写学号/工号和真实姓名");
        }
        if (newPassword == null || newPassword.length() < 6) {
            return SaResult.error("新密码长度不能少于6位");
        }
        TUser user = tUserService.listByUserId(userId);
        if (user == null) {
            return SaResult.error("该学号/工号未注册");
        }
        if (user.getRealName() == null || !user.getRealName().trim().equals(realName.trim())) {
            return SaResult.error("身份验证失败，真实姓名不匹配");
        }
        user.setPassword(BCrypt.hashpw(newPassword));
        user.setUpdateTime(LocalDateTime.now());
        tUserService.updateById(user);
        log.info("用户{}通过忘记密码重置了密码", userId);
        return SaResult.ok("密码重置成功，请使用新密码登录");
    }

    /**
     * 管理员账号列表（管理员登录页工号下拉用，公开接口）
     */
    @GetMapping("/admin-accounts")
    @Operation(summary = "管理员账号列表", description = "返回 system_admin / canteen_admin 账号，供登录页下拉选择")
    public SaResult adminAccounts() {
        LambdaQueryWrapper<TUser> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(TUser::getRole, "canteen_admin", "system_admin");
        wrapper.orderByAsc(TUser::getRole).orderByAsc(TUser::getUserId);
        List<TUser> admins = tUserService.list(wrapper);
        List<Map<String, Object>> result = new ArrayList<>();
        for (TUser u : admins) {
            Map<String, Object> m = new HashMap<>();
            m.put("userId", u.getUserId());
            m.put("username", u.getUsername());
            m.put("realName", u.getRealName());
            m.put("role", u.getRole());
            result.add(m);
        }
        return SaResult.data(result);
    }

    /**
     * 账户注销
     * @return
     */
    @PostMapping("/logout")
    @Operation(summary = "账户注销", description = "用户注销账号，结束当前登录会话")
    public SaResult logout(){
        StpUtil.logout();
        return SaResult.ok();
    }

    @GetMapping("/me")
    @Operation(summary = "获取当前登录用户信息", description = "从 Sa-Token 会话中获取当前登录用户的详细信息")
    public SaResult getMe(){
        long loginId = StpUtil.getLoginIdAsLong();
        log.info("获取当前登录用户，id为{}", loginId);
        TUser tUser = tUserService.getById(loginId);
        if (tUser == null){
            return SaResult.error("未查询到该用户！");
        }
        tUser.setPassword(null);
        tUser.setStatus(null);
        tUser.setCreateTime(null);
        tUser.setUpdateTime(null);
        return SaResult.data(tUser);
    }


    /**
     * 当前用户修改密码
     */
    @PutMapping("/users/password")
    @Operation(summary = "修改密码", description = "当前登录用户修改自己的密码，需提供旧密码验证")
    public SaResult changePassword(@RequestBody Map<String, String> body) {
        String oldPassword = body.get("oldPassword");
        String newPassword = body.get("newPassword");
        if (oldPassword == null || oldPassword.isEmpty()) {
            return SaResult.error("旧密码不能为空");
        }
        if (newPassword == null || newPassword.isEmpty()) {
            return SaResult.error("新密码不能为空");
        }
        if (newPassword.length() < 6) {
            return SaResult.error("新密码长度不能少于6位");
        }
        long loginId = StpUtil.getLoginIdAsLong();
        TUser user = tUserService.getById(loginId);
        if (user == null) return SaResult.error("用户不存在");
        boolean checkpw = BCrypt.checkpw(oldPassword, user.getPassword());
        if (!checkpw) {
            return SaResult.error("旧密码错误");
        }
        String hashpw = BCrypt.hashpw(newPassword);
        user.setPassword(hashpw);
        tUserService.updateById(user);
        return SaResult.ok("密码修改成功，请重新登录");
    }

    /**
     * 当前用户更新自己的个人信息
     */
    @PutMapping("/users")
    @Operation(summary = "更新个人信息", description = "当前登录用户修改自己的基本资料")
    public SaResult updateMyProfile(@RequestBody TUser body) {
        long loginId = StpUtil.getLoginIdAsLong();
        TUser user = tUserService.getById(loginId);
        if (user == null) return SaResult.error("用户不存在");
        if (body.getRealName() != null) user.setRealName(body.getRealName());
        if (body.getUsername() != null) user.setUsername(body.getUsername());
        if (body.getPhone() != null) user.setPhone(body.getPhone());
        if (body.getEmail() != null) user.setEmail(body.getEmail());
        if (body.getAvatar() != null) user.setAvatar(body.getAvatar());
        tUserService.updateById(user);
        return SaResult.ok("保存成功");
    }
}

