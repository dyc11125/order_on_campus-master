package com.dyc.ooc.controller;

import cn.dev33.satoken.annotation.SaCheckRole;
import cn.dev33.satoken.secure.BCrypt;
import cn.dev33.satoken.stp.StpUtil;
import cn.dev33.satoken.util.SaResult;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dyc.ooc.domain.pojo.TCanteen;
import com.dyc.ooc.domain.pojo.TUser;
import com.dyc.ooc.mapper.TCanteenMapper;
import com.dyc.ooc.service.TUserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;

/**
 * 用户管理处理器
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/users")
@Tag(name = "用户管理", description = "用户 CRUD、启用/禁用等管理接口")
public class UserController {

    @Autowired
    private TUserService tUserService;

    @Autowired
    private TCanteenMapper tCanteenMapper;

    /**
     * 分页查询用户列表
     * @param role    角色筛选
     * @param keyword 关键字搜索：学号/姓名/用户名
     * @param page    页码，默认1
     * @param size    每页条数，默认10
     */
    @GetMapping
    @Operation(summary = "查询用户列表", description = "支持角色筛选和关键字搜索，分页返回")
    @SaCheckRole("system_admin")
    public SaResult listUsers(
            @RequestParam(value = "role", required = false) String role,
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "page", defaultValue = "1") Integer page,
            @RequestParam(value = "size", defaultValue = "10") Integer size) {
        log.info("查询用户列表, role={}, keyword={}, page={}/{}", role, keyword, page, size);

        Page<TUser> pageParam = new Page<>(page, size);
        LambdaQueryWrapper<TUser> wrapper = new LambdaQueryWrapper<>();

        // 角色筛选
        if (role != null && !role.isEmpty()) {
            wrapper.eq(TUser::getRole, role);
        }
        // 关键字搜索（学号、姓名、用户名）
        if (keyword != null && !keyword.isEmpty()) {
            wrapper.and(w -> w
                    .like(TUser::getUserId, keyword)
                    .or().like(TUser::getRealName, keyword)
                    .or().like(TUser::getUsername, keyword)
            );
        }
        // 不返回密码
        wrapper.select(TUser.class, f -> !f.getColumn().equals("password"));
        wrapper.orderByDesc(TUser::getCreateTime);

        Page<TUser> result = tUserService.page(pageParam, wrapper);

        // 查所有食堂，构建 adminId → canteenName 映射
        List<TCanteen> allCanteens = tCanteenMapper.selectList(null);
        Map<Long, String> canteenMap = new HashMap<>();
        for (TCanteen c : allCanteens) {
            if (c.getAdminId() != null) canteenMap.put(c.getAdminId(), c.getName());
        }

        // 清除时间字段，附加食堂名称
        List<Map<String, Object>> records = new ArrayList<>();
        for (TUser u : result.getRecords()) {
            u.setCreateTime(null);
            u.setUpdateTime(null);
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", u.getId());
            item.put("userId", u.getUserId());
            item.put("username", u.getUsername());
            item.put("realName", u.getRealName());
            item.put("phone", u.getPhone());
            item.put("email", u.getEmail());
            item.put("role", u.getRole());
            item.put("avatar", u.getAvatar());
            item.put("status", u.getStatus());
            // 食堂管理员：附上负责的食堂名
            item.put("canteenId", null);
            item.put("canteenName", null);
            if ("canteen_admin".equals(u.getRole())) {
                for (TCanteen c : allCanteens) {
                    if (u.getId().equals(c.getAdminId())) {
                        item.put("canteenId", c.getId());
                        item.put("canteenName", c.getName());
                        break;
                    }
                }
            }
            records.add(item);
        }

        Map<String, Object> pageData = new HashMap<>();
        pageData.put("records", records);
        pageData.put("total", result.getTotal());
        pageData.put("current", result.getCurrent());
        pageData.put("size", result.getSize());
        return SaResult.data(pageData);
    }

    /**
     * 根据 ID 查询用户详情
     */
    @GetMapping("/{id}")
    @Operation(summary = "查询用户详情")
    @SaCheckRole("system_admin")
    public SaResult getUserById(@PathVariable("id") Long id) {
        log.info("查询用户详情, id={}", id);
        TUser user = tUserService.getByUserId(id);
        if (user == null) {
            return SaResult.error("用户不存在");
        }
        user.setPassword(null);
        return SaResult.data(user);
    }


    /**
     * 新增用户（管理员创建）
     */
    @PostMapping
    @Operation(summary = "新增用户")
    @SaCheckRole("system_admin")
    public SaResult createUser(@RequestBody TUser tUser) {
        log.info("新增用户, userId={}", tUser.getUserId());

        // 校验学号唯一
        if (tUser.getUserId() == null || tUser.getUserId().isEmpty()) {
            return SaResult.error("学号/工号不能为空");
        }
        TUser existing = tUserService.listByUserId(tUser.getUserId());
        if (existing != null) {
            return SaResult.error("该学号/工号已存在");
        }

        // 默认密码 123456（BCrypt 加密）
        if (tUser.getPassword() == null || tUser.getPassword().isEmpty()) {
            tUser.setPassword("123456");
        }
        tUser.setPassword(BCrypt.hashpw(tUser.getPassword()));

        // 默认角色 student
        if (tUser.getRole() == null || tUser.getRole().isEmpty()) {
            tUser.setRole("student");
        }
        tUser.setStatus(1);
        tUser.setCreateTime(LocalDateTime.now());
        tUser.setUpdateTime(LocalDateTime.now());

        boolean saved = tUserService.save(tUser);
        return saved ? SaResult.ok("创建成功") : SaResult.error("创建失败");
    }

    /**
     * 修改用户信息
     */
    @PutMapping("/{id}")
    @Operation(summary = "修改用户信息")
    @SaCheckRole("system_admin")
    public SaResult updateUser(@PathVariable("id") Long id, @RequestBody TUser tUser) {
        log.info("修改用户信息, id={}", id);
        TUser existing = tUserService.getById(id);
        if (existing == null) {
            return SaResult.error("用户不存在");
        }

        // 工号/学号是登录键，不允许修改（改它会破坏登录与初始化器幂等判断）
        if (tUser.getUserId() != null && !tUser.getUserId().equals(existing.getUserId())) {
            return SaResult.error("工号/学号不可修改");
        }

        tUser.setId(id);
        // 密码字段不允许通过此接口修改，保持原值
        tUser.setPassword(existing.getPassword());
        tUser.setUpdateTime(LocalDateTime.now());

        boolean updated = tUserService.updateById(tUser);
        return updated ? SaResult.ok("更新成功") : SaResult.error("更新失败");
    }

    /**
     * 删除用户
     */
    @DeleteMapping("/{id}")
    @Operation(summary = "删除用户")
    @SaCheckRole("system_admin")
    public SaResult deleteUser(@PathVariable("id") Long id) {
        log.info("删除用户, id={}", id);
        TUser existing = tUserService.getById(id);
        if (existing == null) {
            return SaResult.error("用户不存在");
        }
        boolean removed = tUserService.removeById(id);
        return removed ? SaResult.ok("删除成功") : SaResult.error("删除失败");
    }

    /**
     * 踢人下线（系统管理员强制指定用户退出登录并禁用账号，登录接口拒绝禁用账号）
     */
    @PostMapping("/{id}/kickout")
    @Operation(summary = "踢人下线", description = "系统管理员强制指定用户下线并禁用账号，其所有登录会话立即失效且无法重新登录")
    @SaCheckRole("system_admin")
    public SaResult kickout(@PathVariable("id") Long id) {
        log.info("踢人下线, id={}", id);
        TUser existing = tUserService.getById(id);
        if (existing == null) {
            return SaResult.error("用户不存在");
        }
        // 禁用账号（登录接口校验 status，禁用后无法重新登录）
        TUser update = new TUser();
        update.setId(id);
        update.setStatus(0);
        update.setUpdateTime(LocalDateTime.now());
        tUserService.updateById(update);
        // 踢掉现有全部登录会话（会话在 Redis，即时全局生效）
        StpUtil.kickout(id);
        return SaResult.ok("已强制该用户下线并禁用账号");
    }

    /**
     * 启用/禁用用户
     */
    @PatchMapping("/{id}/status")
    @Operation(summary = "启用/禁用用户")
    @SaCheckRole("system_admin")
    public SaResult toggleStatus(@PathVariable("id") Long id, @RequestBody Map<String, Integer> body) {
        Integer status = body.get("status");
        log.info("切换用户状态, id={}, status={}", id, status);

        if (status == null || (status != 0 && status != 1)) {
            return SaResult.error("状态值无效（0=禁用, 1=正常）");
        }
        TUser existing = tUserService.getById(id);
        if (existing == null) {
            return SaResult.error("用户不存在");
        }

        TUser update = new TUser();
        update.setId(id);
        update.setStatus(status);
        update.setUpdateTime(LocalDateTime.now());

        boolean updated = tUserService.updateById(update);
        // 禁用时同步踢下线，已有会话立即失效
        if (updated && status == 0) {
            StpUtil.kickout(id);
        }
        return updated ? SaResult.ok(status == 1 ? "已启用" : "已禁用并强制下线") : SaResult.error("操作失败");
    }

    /**
     * 重置用户密码
     */
    @PatchMapping("/{id}/reset-password")
    @Operation(summary = "重置用户密码")
    @SaCheckRole("system_admin")
    public SaResult resetPassword(@PathVariable("id") Long id, @RequestBody(required = false) Map<String, String> body) {
        log.info("重置用户密码, id={}", id);
        TUser existing = tUserService.getById(id);
        if (existing == null) {
            return SaResult.error("用户不存在");
        }

        String newPassword = (body != null && body.get("password") != null) ? body.get("password") : "123456";
        TUser update = new TUser();
        update.setId(id);
        update.setPassword(BCrypt.hashpw(newPassword));
        update.setUpdateTime(LocalDateTime.now());

        boolean updated = tUserService.updateById(update);
        return updated ? SaResult.ok("密码已重置成功") : SaResult.error("重置失败");
    }
}
