package com.dyc.ooc.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.concurrent.TimeUnit;

@Configuration
public class WebConfig implements WebMvcConfigurer {
    // 静态资源映射 + 缓存策略：
    // - index.html 不缓存（每次发版后浏览器必须拉新入口，否则引用不到新的哈希产物）
    // - assets/** 哈希文件名长期缓存（文件名变了自然会拉新的）
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/*.html")
                .addResourceLocations("classpath:/static/")
                .setCacheControl(CacheControl.noCache());
        registry.addResourceHandler("/assets/**")
                .addResourceLocations("classpath:/static/assets/")
                .setCacheControl(CacheControl.maxAge(365, TimeUnit.DAYS).cachePublic());
        registry.addResourceHandler("/**")
                .addResourceLocations("classpath:/static/");
    }

    // 根路径和前端 SPA 路由都跳转到首页
    //
    // 这一组转发是必需的，不是可选的：下面 addResourceHandlers 里的 "/**" 会把任何没匹配上
    // 的路径当成静态文件去找（/pay/result → classpath:/static/pay/result），找不到就 404
    // 白页。Spring 没有"静态文件找不到就回 index.html"的默认行为，SPA 的 history 路由
    // 必须在这里显式兜底。/admin-login 踩过同样的坑（问题 7）。
    //
    // 顺序上不会跟资源处理器打架：ViewControllerRegistry 注册进 SimpleUrlHandlerMapping
    // （order = 1），排在资源处理器的映射之前。
    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        registry.addViewController("/").setViewName("forward:/index.html");
        registry.addViewController("/login").setViewName("forward:/index.html");
        registry.addViewController("/admin-login").setViewName("forward:/index.html");
        registry.addViewController("/forgot-password").setViewName("forward:/index.html");
        registry.addViewController("/cart").setViewName("forward:/index.html");
        registry.addViewController("/profile").setViewName("forward:/index.html");
        registry.addViewController("/seckill").setViewName("forward:/index.html");
        registry.addViewController("/rankings").setViewName("forward:/index.html");
        registry.addViewController("/orders").setViewName("forward:/index.html");
        registry.addViewController("/orders/**").setViewName("forward:/index.html");
        registry.addViewController("/canteen/**").setViewName("forward:/index.html");
        registry.addViewController("/admin").setViewName("forward:/index.html");
        registry.addViewController("/admin/**").setViewName("forward:/index.html");
        registry.addViewController("/system").setViewName("forward:/index.html");
        registry.addViewController("/system/**").setViewName("forward:/index.html");
        // 支付宝支付回跳页：alipay.return_url 的落点，浏览器付完款会被 302 到这里
        registry.addViewController("/pay/result").setViewName("forward:/index.html");
    }
}