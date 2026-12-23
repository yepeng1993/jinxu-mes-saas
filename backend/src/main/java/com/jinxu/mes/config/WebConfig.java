package com.jinxu.mes.config;

import cn.dev33.satoken.interceptor.SaInterceptor;
import com.jinxu.mes.interceptor.AuthInterceptor;
import com.jinxu.mes.interceptor.RateLimitInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Web 配置：CORS + 拦截器
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    /** 允许跨域的来源白名单（逗号分隔），可通过环境变量 CORS_ALLOWED_ORIGINS 覆盖 */
    @Value("${CORS_ALLOWED_ORIGINS:http://localhost:5173,http://127.0.0.1:5173}")
    private String allowedOrigins;

    private final AuthInterceptor authInterceptor;
    private final RateLimitInterceptor rateLimitInterceptor;

    public WebConfig(AuthInterceptor authInterceptor, RateLimitInterceptor rateLimitInterceptor) {
        this.authInterceptor = authInterceptor;
        this.rateLimitInterceptor = rateLimitInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // 限流/反爬最先执行（order 越小越先），在鉴权之前拦截高频请求
        registry.addInterceptor(rateLimitInterceptor)
                .addPathPatterns("/**")
                .order(-1);

        // 注意：拦截器路径pattern相对于 context-path(/api)，故此处不带 /api 前缀
        registry.addInterceptor(authInterceptor)
                .addPathPatterns("/**")
                .excludePathPatterns(
                        "/auth/login",
                        "/auth/health",
                        "/public/**",
                        "/webjars/**",
                        "/v3/api-docs/**",
                        "/swagger-ui/**",
                        "/swagger-ui.html",
                        "/favicon.ico",
                        "/error"
                );

        // Sa-Token 注解鉴权（@SaCheckRole / @SaCheckPermission 等）：
        // 必须晚于 auth 拦截器（order 0）执行，order 1 保证校验注解时租户上下文已就绪。
        // 无参构造默认开启注解鉴权；未标注注解的接口不受影响。
        registry.addInterceptor(new SaInterceptor())
                .addPathPatterns("/**")
                .order(1);
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
                .allowedOriginPatterns(allowedOrigins.split(","))
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH")
                .allowedHeaders("*")
                .allowCredentials(true)
                .maxAge(3600);
    }
}
