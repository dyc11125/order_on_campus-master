package com.dyc.ooc.config;

import cn.dev33.satoken.context.SaHolder;
import cn.dev33.satoken.interceptor.SaInterceptor;
import cn.dev33.satoken.router.SaRouter;
import cn.dev33.satoken.stp.StpUtil;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Sa-Token 拦截器配置
 * <p>
 * 认证策略（按优先级）：
 * 1. 登录/注册 — 完全公开
 * 2. 食堂/菜品/窗口的 GET 查询 — 游客可访问
 * 3. 上传接口 / Druid 监控 / Swagger 文档 — 需登录
 * 4. 其余所有 API — 需登录
 * 5. 管理员操作 — 由 @SaCheckRole 注解在 Controller 层控制
 */
@Configuration
public class SaTokenConfig implements WebMvcConfigurer {

    @Value("${upload.dir}")
    private String uploadDir;

    /**
     * 判断当前请求是否为 GET 方法
     */
    private boolean isGetRequest() {
        return "GET".equalsIgnoreCase(SaHolder.getRequest().getMethod());
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new SaInterceptor(handle -> {
            // ===== 1. 食堂/菜品/窗口：GET 请求游客可访问，写操作需登录 =====
            SaRouter.match("/api/v1/canteens/**", r -> {
                if (!isGetRequest()) StpUtil.checkLogin();
            });
            SaRouter.match("/api/v1/dishes/**", r -> {
                if (!isGetRequest()) StpUtil.checkLogin();
            });
            SaRouter.match("/api/v1/windows/**", r -> {
                if (!isGetRequest()) StpUtil.checkLogin();
            });

            // ===== 2. 上传接口需要登录 =====
            SaRouter.match("/api/v1/upload/**", StpUtil::checkLogin);

            // ===== 3. 监控和文档需要登录 =====
            SaRouter.match("/druid/**", StpUtil::checkLogin);
            SaRouter.match("/v3/api-docs/**", StpUtil::checkLogin);
            SaRouter.match("/swagger-ui/**", StpUtil::checkLogin);
            SaRouter.match("/docs", StpUtil::checkLogin);

            // ===== 4. 其余所有 /api/v1/** 需要登录 =====
            SaRouter.match("/api/v1/**", StpUtil::checkLogin);
        }))
        .addPathPatterns("/**")
        .excludePathPatterns(
                // 认证相关公开接口
                "/api/v1/auth/login",
                "/api/v1/auth/register",
                // 前端 SPA 路由（由 Vue Router 处理鉴权）
                "/", "/login", "/cart", "/profile",
                "/orders", "/orders/**",
                "/canteen/**",
                "/admin", "/admin/**",
                "/system", "/system/**",
                // 上传后的静态资源（直接访问 /uploads/xxx.png）
                "/uploads/**",
                // Spring Boot 默认静态资源
                "/index.html", "/assets/**", "/images/**", "/favicon.svg", "/icons.svg",
                // 默认错误页面
                "/error"
        );
    }

    /**
     * 上传文件的静态资源映射
     */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/uploads/**")
                .addResourceLocations("file:" + uploadDir + "/");
    }

    /**
     * CORS 跨域配置
     * <p>
     * 注意：allowCredentials(true) 时 allowedOriginPatterns 不能为 "*"
     */
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
                .allowedOriginPatterns(
                        "http://localhost:*",
                        "http://127.0.0.1:*"
                )
                .allowCredentials(true)
                .maxAge(3600)
                .allowedHeaders("*")
                .allowedMethods("*");
    }
}
