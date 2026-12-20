package com.gzu.meeting.common;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** 注册登录拦截器，允许前端跨域调试并暴露 Authorization 响应头。 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Autowired
    private LoginInterceptor loginInterceptor;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(loginInterceptor)
                .addPathPatterns("/**")
                .excludePathPatterns(
                        "/auth/login", "/auth/register", "/auth/logout", "/health",
                        "/", "/index.html", "/css/**", "/js/**",
                        "/doc.html", "/v3/api-docs", "/v3/api-docs/**",
                        "/swagger-ui/**", "/swagger-ui.html", "/webjars/**",
                        "/favicon.ico", "/error");
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        // 只放开本机页面调试的两个来源；同源访问或经 Nginx 反代时不涉及跨域。
        // 前端部署到其他域名时，在这里替换为实际来源（不要用 * 与凭证搭配）。
        registry.addMapping("/**")
                .allowedOrigins("http://localhost:8082", "http://127.0.0.1:8082")
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .exposedHeaders("Authorization")
                .allowCredentials(true)
                .maxAge(3600);
    }
}
