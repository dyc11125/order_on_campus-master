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
 * <p>
 * 唯一的例外是<b>支付宝异步通知</b>（{@code /api/v1/pay/alipay/notify}）：它由支付宝的服务器
 * 发起、身上没有我们的登录态，只能放进 {@code excludePathPatterns} 完全公开。
 * 这类「公开但会写数据」的接口，安全性必须由<b>验签 + app_id 校验</b>承担，而不是登录态——
 * 这也是为什么那两个校验一步都不能省（见 PaymentController.alipayNotify）。
 * <p>
 * 公开路径的名单统一收在 {@code excludePathPatterns} 里，不在下面的判定分支里开特例：
 * 前者是「名单」（谁不用登录），后者是「策略」（什么要登录），分开写才能一眼审完。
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
                        || path.startsWith("/api/v1/seckill")
                        || path.startsWith("/api/v1/rankings"));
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
                // 支付宝异步通知 —— 支付宝的服务器发过来的，身上没有我们的登录态，
                // 不放行会被这里的 StpUtil.checkLogin() 直接 401 挡掉，支付结果永远进不来。
                // 【必须写精确路径】写成 "/api/v1/pay/**" 会把同一个 Controller 下的
                // 「发起支付」和「主动查询」一并放行——那两个接口第一步就要取登录态做
                // 订单归属校验（validateOrderOwnership），放行等于把校验的输入抽掉。
                // 本接口不靠登录态保证安全，靠的是验签 + app_id 校验（见 PaymentController.alipayNotify）
                "/api/v1/pay/alipay/notify",
                // 前端 SPA 路由（由 Vue Router 处理鉴权）
                // 注：这组路径其实一个判定分支都不命中——本拦截器的 body 只检查
                // /druid/、/swagger-ui/、/v3/api-docs、/docs 和 /api/v1/**。
                // 列在这里是让「不拦哪些路径」这份名单保持完整、可一眼审完，
                // 不要按"少写一个就会 401"去理解（少写不会 401，但名单会变得不可信）。
                "/", "/login", "/cart", "/profile", "/seckill", "/rankings",
                "/orders", "/orders/**",
                "/canteen/**",
                "/admin", "/admin/**",
                "/system", "/system/**",
                // 支付宝支付回跳页：alipay.return_url 的落点，浏览器付完款会被 302 到这里
                "/pay/result",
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
