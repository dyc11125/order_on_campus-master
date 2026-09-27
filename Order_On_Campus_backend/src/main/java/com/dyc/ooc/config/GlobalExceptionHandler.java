package com.dyc.ooc.config;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.exception.NotPermissionException;
import cn.dev33.satoken.exception.NotRoleException;
import cn.dev33.satoken.util.SaResult;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 全局异常处理器
 * 统一捕获 Sa-Token 认证鉴权异常，返回标准 JSON 响应
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * 未登录异常：Token 缺失、过期、无效
     */
    @ExceptionHandler(NotLoginException.class)
    public SaResult handleNotLoginException(NotLoginException e, HttpServletRequest request) {
        log.warn("未登录拦截: {} | 请求: {} {}", e.getMessage(), request.getMethod(), request.getRequestURI());
        return SaResult.error("未登录或登录已过期，请重新登录").setCode(401);
    }

    /**
     * 无角色权限异常
     */
    @ExceptionHandler(NotRoleException.class)
    public SaResult handleNotRoleException(NotRoleException e, HttpServletRequest request) {
        log.warn("角色权限不足: {} | 请求: {} {}", e.getMessage(), request.getMethod(), request.getRequestURI());
        return SaResult.error("无权限访问，角色权限不足").setCode(403);
    }

    /**
     * 无操作权限异常
     */
    @ExceptionHandler(NotPermissionException.class)
    public SaResult handleNotPermissionException(NotPermissionException e, HttpServletRequest request) {
        log.warn("操作权限不足: {} | 请求: {} {}", e.getMessage(), request.getMethod(), request.getRequestURI());
        return SaResult.error("无权限执行此操作").setCode(403);
    }
}
