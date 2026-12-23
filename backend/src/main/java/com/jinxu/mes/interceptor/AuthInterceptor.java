package com.jinxu.mes.interceptor;

import cn.dev33.satoken.stp.StpUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jinxu.mes.common.result.R;
import com.jinxu.mes.tenant.TenantContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 多租户 + 登录拦截器
 * 1. 从 Sa-Token 获取登录用户 tenantId，设置 TenantContext
 * 2. 行业包 + SaaS 模式在登录时已缓存，这里从上下文取
 * <p>fail-fast：会话取不到 tenantId 时直接返回 401 并终止请求链，
 * 避免后续业务因缺少租户上下文而报 500 或越权。</p>
 */
@Slf4j
@Component
public class AuthInterceptor implements HandlerInterceptor {

    private final ObjectMapper objectMapper;

    public AuthInterceptor(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // OPTIONS 放行
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        // 白名单路径
        String uri = request.getRequestURI();
        if (isWhitelist(uri)) {
            return true;
        }

        // 鉴权
        try {
            StpUtil.checkLogin();
        } catch (Exception e) {
            writeUnauthorized(response);
            return false;
        }

        // 设置租户上下文：取不到 tenantId 直接 401 并终止请求链（fail-fast）
        Long tenantId;
        try {
            tenantId = readLong("tenantId");
            if (tenantId == null) {
                log.warn("[Auth] 会话缺少 tenantId，拒绝访问 uri={}", uri);
                writeUnauthorized(response);
                return false;
            }
            TenantContext.setTenantId(tenantId);
            TenantContext.setTenantCode(readString("tenantCode"));
            TenantContext.setIndustryPackage(readString("industryPackage"));
            TenantContext.setSaasMode(readBoolean("saasMode"));
        } catch (Exception e) {
            log.warn("[Auth] 读取租户上下文失败: {}", e.getMessage());
            writeUnauthorized(response);
            return false;
        }

        log.debug("[Auth] userId={} tenantId={} uri={}", StpUtil.getLoginId(), tenantId, uri);
        return true;
    }

    /**
     * 写出 401 未认证响应并终止请求链
     *
     * @param response 响应对象
     */
    private void writeUnauthorized(HttpServletResponse response) {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json;charset=UTF-8");
        try {
            response.getWriter().write(objectMapper.writeValueAsString(R.unauth()));
        } catch (Exception ex) {
            log.warn("[Auth] 写出 401 响应失败: {}", ex.getMessage());
        }
    }

    private Object sessionGet(String key) {
        return StpUtil.getSession().get(key);
    }

    private Long readLong(String key) {
        Object v = sessionGet(key);
        return v == null ? null : Long.valueOf(v.toString());
    }

    private String readString(String key) {
        Object v = sessionGet(key);
        return v == null ? null : v.toString();
    }

    private Boolean readBoolean(String key) {
        Object v = sessionGet(key);
        return v == null ? null : Boolean.valueOf(v.toString());
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        TenantContext.clear();
    }

    /**
     * 白名单：仅登录、健康检查与静态文档放行
     * 注意：getRequestURI() 含 context-path(/api)，故此处用带 /api 前缀的完整路径判断。
     * /api/auth/profile、/api/auth/menus 等需要登录并设置租户上下文，不能放行。
     */
    private boolean isWhitelist(String uri) {
        return uri.equals("/api/auth/login")
                || uri.equals("/api/auth/health")
                || uri.startsWith("/api/public/")
                || uri.startsWith("/webjars")
                || uri.startsWith("/v3/api-docs")
                || uri.startsWith("/api/v3/api-docs")
                || uri.startsWith("/swagger-ui")
                || uri.startsWith("/api/swagger-ui")
                || uri.startsWith("/api/swagger-ui.html")
                || uri.endsWith("/favicon.ico")
                || uri.endsWith("/error");
    }
}
