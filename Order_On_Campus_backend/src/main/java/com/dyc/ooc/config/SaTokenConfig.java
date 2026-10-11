package com.dyc.ooc.config;

import cn.dev33.satoken.context.SaHolder;
import cn.dev33.satoken.interceptor.SaInterceptor;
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
            // 注意：不用 SaRouter.match 的多条规则写法——Sa-Token 1.45.0 起
            // SaRouter.match 匹配成功不再隐式 stop（旧版会），多条规则会全部穿透，
            // 游客放行规则形同虚设（问题 18）。这里改为显式的 startsWith 路由判定，
            // 不依赖框架的路径匹配细节。
            String path = SaHolder.getRequest().getRequestPath();

            // ===== 1. 监控和文档：一律需要登录 =====
            if (path.startsWith("/druid/") || path.startsWith("/swagger-ui/")
                    || path.startsWith("/v3/api-docs") || path.equals("/docs")) {
                StpUtil.checkLogin();
                return;
            }

            // ===== 2. /api/v1/**：默认需要登录 =====
            if (path.startsWith("/api/v1/")) {
                // 游客可读资源（GET）：食堂/菜品/窗口/秒杀列表
                boolean guestReadableGet = isGetRequest()
                        && (path.startsWith("/api/v1/canteens")
                        || path.startsWith("/api/v1/dishes")
                        || path.startsWith("/api/v1/windows")
                        || path.startsWith("/api/v1/seckill"));
                // 写操作与其余接口一律需要登录（管理员角色由 @SaCheckRole 控制）
                if (!guestReadableGet) {
                    StpUtil.checkLogin();
                }
            }
        }))
        .addPathPatterns("/**")
        .excludePathPatterns(
                // 认证相关公开接口
                "/api/v1/auth/login",
                "/api/v1/auth/register",
                // 管理员账号列表（登录页工号下拉）
                "/api/v1/auth/admin-accounts",
                // 全部账号列表（登录页/忘记密码页学号下拉）
                "/api/v1/auth/accounts",
                // 忘记密码
                "/api/v1/auth/forgot-password",
                // 前端 SPA 路由（由 Vue Router 处理鉴权）
                "/", "/login", "/cart", "/profile", "/seckill",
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
