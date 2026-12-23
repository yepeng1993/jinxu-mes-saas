package com.jinxu.mes.interceptor;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jinxu.mes.common.exception.ErrorMsg;
import com.jinxu.mes.common.result.R;
import com.jinxu.mes.config.RateLimitProperties;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.net.InetAddress;
import java.util.concurrent.TimeUnit;

/**
 * 限流 / 反爬拦截器（最先执行，order = -1）
 * <p>两层防御：</p>
 * <ol>
 *   <li>自定义请求头校验：缺少 / 不符 {@code X-Client: web} 即拒绝（拦截简单脚本型爬虫）</li>
 *   <li>单 IP 固定窗口计数限流：普通接口与登录接口不同阈值，超限返回 429</li>
 * </ol>
 * <p>基于 Redis 计数，键形如 {@code rate_limit:{scope}:{ip}:{窗口分钟}}，天然跨实例生效。</p>
 */
@Slf4j
@Component
public class RateLimitInterceptor implements HandlerInterceptor {

    /** 固定窗口长度：秒（略大于 1 分钟，避免临界丢计数） */
    private static final long WINDOW_SECONDS = 70L;

    private final RateLimitProperties props;
    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    public RateLimitInterceptor(RateLimitProperties props, StringRedisTemplate redis, ObjectMapper objectMapper) {
        this.props = props;
        this.redis = redis;
        this.objectMapper = objectMapper;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!props.isEnabled() || "OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String uri = request.getRequestURI();
        // 健康检查 / 接口文档等静态资源不限流，避免误伤探活
        if (isExempt(uri)) {
            return true;
        }

        // 1. 反爬：自定义请求头校验
        if (props.isClientHeaderCheck()) {
            String client = request.getHeader(props.getClientHeaderName());
            if (!props.getClientHeaderValue().equalsIgnoreCase(client)) {
                log.warn("[RateLimit] 非法来源，缺少请求头 {} uri={} ip={}",
                        props.getClientHeaderName(), uri, clientIp(request));
                write(response, R.FORBIDDEN, ErrorMsg.ILLEGAL_CLIENT);
                return false;
            }
        }

        // 2. 限流：单 IP 固定窗口计数
        boolean login = "/api/auth/login".equals(uri);
        String scope = login ? "login" : "api";
        int limit = login ? props.getLoginPerMinute() : props.getGlobalPerMinute();
        String ip = clientIp(request);
        String key = "rate_limit:" + scope + ":" + ip + ":" + (System.currentTimeMillis() / 60_000L);
        try {
            Long count = redis.opsForValue().increment(key);
            if (count != null && count == 1L) {
                redis.expire(key, WINDOW_SECONDS, TimeUnit.SECONDS);
            }
            if (count != null && count > limit) {
                log.warn("[RateLimit] 触发限流 scope={} ip={} uri={} count={}/{}", scope, ip, uri, count, limit);
                write(response, R.TOO_MANY_REQUESTS,
                        login ? ErrorMsg.LOGIN_TOO_FREQUENT : ErrorMsg.TOO_MANY_REQUESTS);
                return false;
            }
        } catch (Exception e) {
            // 限流基建异常时放行，避免 Redis 抖动导致整站不可用（同时告警便于排查）
            log.error("[RateLimit] 限流计数异常，本次放行 uri={} ip={}: {}", uri, ip, e.getMessage());
        }
        return true;
    }

    /** 写 JSON 响应并终止请求链（HTTP 状态码即业务码） */
    private void write(HttpServletResponse response, int code, String msg) {
        response.setStatus(code);
        response.setContentType("application/json;charset=UTF-8");
        try {
            response.getWriter().write(objectMapper.writeValueAsString(R.fail(code, msg)));
        } catch (Exception e) {
            log.warn("[RateLimit] 写出响应失败: {}", e.getMessage());
        }
    }

    /**
     * 取真实客户端 IP。
     * <p>仅当请求来源（remoteAddr）命中受信任代理名单时，才采信转发头声明的客户端 IP：
     * 优先 X-Real-IP（入口 Nginx 覆盖写入），其次 X-Forwarded-For 最右一段；
     * 否则一律以真实来源 IP 计数，避免客户端伪造转发头绕过限流。</p>
     */
    private String clientIp(HttpServletRequest request) {
        String remote = request.getRemoteAddr();
        if (props.isTrustForwardedIp() && isTrustedProxy(remote)) {
            String realIp = request.getHeader("X-Real-IP");
            if (realIp != null && !realIp.isBlank()) {
                return realIp.trim();
            }
            String xff = request.getHeader("X-Forwarded-For");
            if (xff != null && !xff.isBlank()) {
                int comma = xff.lastIndexOf(',');
                return (comma >= 0 ? xff.substring(comma + 1) : xff).trim();
            }
        }
        return remote;
    }

    /**
     * 判断来源 IP 是否属于受信任代理（单个 IP 精确匹配，或 CIDR 网段包含）。
     * <p>解析失败的条目忽略，避免配置笔误导致全部来源被拒绝采信转发头。</p>
     */
    private boolean isTrustedProxy(String remoteAddr) {
        if (remoteAddr == null || remoteAddr.isBlank() || props.getTrustedProxies() == null) {
            return false;
        }
        InetAddress remote;
        try {
            remote = InetAddress.getByName(remoteAddr);
        } catch (Exception e) {
            return false;
        }
        for (String entry : props.getTrustedProxies()) {
            if (entry == null || entry.isBlank()) {
                continue;
            }
            String rule = entry.trim();
            if (!rule.contains("/")) {
                // 单个 IP 精确匹配（同时覆盖 IPv4 与 IPv6 回环）
                if (remote.getHostAddress().equalsIgnoreCase(rule)) {
                    return true;
                }
                continue;
            }
            try {
                String[] parts = rule.split("/", 2);
                InetAddress network = InetAddress.getByName(parts[0]);
                int prefix = Integer.parseInt(parts[1].trim());
                byte[] netBytes = network.getAddress();
                byte[] remoteBytes = remote.getAddress();
                // IPv4 与 IPv6 不同族不匹配
                if (netBytes.length != remoteBytes.length || prefix < 0 || prefix > 8 * netBytes.length) {
                    continue;
                }
                int fullBytes = prefix / 8;
                int remBits = prefix % 8;
                boolean matched = true;
                for (int i = 0; i < fullBytes; i++) {
                    if (netBytes[i] != remoteBytes[i]) {
                        matched = false;
                        break;
                    }
                }
                if (matched && remBits > 0) {
                    int mask = 0xFF << (8 - remBits) & 0xFF;
                    matched = (netBytes[fullBytes] & mask) == (remoteBytes[fullBytes] & mask);
                }
                if (matched) {
                    return true;
                }
            } catch (Exception ignored) {
                // 配置条目非法，跳过
            }
        }
        return false;
    }

    /** 免限流路径（健康检查、接口文档静态资源） */
    private boolean isExempt(String uri) {
        return uri.equals("/api/auth/health")
                || uri.startsWith("/swagger-ui.html")
                || uri.startsWith("/api/swagger-ui.html")
                || uri.startsWith("/webjars")
                || uri.startsWith("/v3/api-docs")
                || uri.startsWith("/api/v3/api-docs")
                || uri.startsWith("/swagger-ui")
                || uri.startsWith("/api/swagger-ui")
                || uri.endsWith("/favicon.ico")
                || uri.endsWith("/error");
    }
}
