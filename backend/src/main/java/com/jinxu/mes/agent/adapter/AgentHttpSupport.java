package com.jinxu.mes.agent.adapter;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.HashMap;
import java.util.Map;

/**
 * 能力插件外部调用传输支撑。
 *
 * <p>集中封装外部能力实现（HTTP 微服务 / 云函数 / LLM）的客户端构建、
 * 超时与认证头处理，供各适配器 Agent 复用，避免每个适配器各写一套 HTTP 逻辑。</p>
 */
@Component
public class AgentHttpSupport {

    /** 默认超时（毫秒） */
    public static final long DEFAULT_TIMEOUT_MS = 30_000L;

    private final ObjectMapper objectMapper;

    public AgentHttpSupport(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /**
     * 取配置的超时（毫秒）。
     *
     * @param config 能力配置
     * @return 超时毫秒
     */
    public long timeout(AgentConfig config) {
        Object v = config.getConfig().get("timeoutMs");
        if (v instanceof Number n) {
            return n.longValue();
        }
        if (v != null) {
            try {
                return Long.parseLong(v.toString());
            } catch (NumberFormatException ignored) {
                // 非法值回退默认
            }
        }
        return DEFAULT_TIMEOUT_MS;
    }

    /**
     * 构建带超时的 RestClient（每次调用新建，外部调用非高频，避免共享客户端状态）。
     *
     * @param config 能力配置
     * @return RestClient
     */
    public RestClient client(AgentConfig config) {
        long timeout = timeout(config);
        var factory = new org.springframework.http.client.SimpleClientHttpRequestFactory();
        factory.setConnectTimeout((int) timeout);
        factory.setReadTimeout((int) timeout);
        return RestClient.builder().requestFactory(factory).build();
    }

    /**
     * 构建认证头。
     *
     * @param config 能力配置
     * @return 认证头（无认证返回空 map）
     */
    public Map<String, String> authHeaders(AgentConfig config) {
        String auth = config.getAuth();
        if (auth == null || "none".equalsIgnoreCase(auth)) {
            return Map.of();
        }
        Map<String, String> headers = new HashMap<>();
        Map<String, String> cred = config.getAuthConfig() == null ? Map.of() : config.getAuthConfig();
        switch (auth.toLowerCase()) {
            case "bearer" -> headers.put("Authorization", "Bearer " + cred.getOrDefault("token", ""));
            case "apikey" -> headers.put("X-API-Key", cred.getOrDefault("apiKey", cred.getOrDefault("token", "")));
            case "header" -> {
                String name = cred.getOrDefault("headerName", "X-Token");
                headers.put(name, cred.getOrDefault("headerValue", ""));
            }
            default -> {
                // 未知方式按无认证处理
            }
        }
        return headers;
    }

    /**
     * 暴露配置的 ObjectMapper，供适配器构建请求/解析响应。
     *
     * @return ObjectMapper
     */
    public ObjectMapper mapper() {
        return objectMapper;
    }

    /**
     * 对象转 JSON 字符串（用于日志等场景，不抛异常）。
     *
     * @param obj 对象
     * @return JSON 字符串
     */
    public String toJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            return String.valueOf(obj);
        }
    }

    /**
     * 便捷方法：返回 JSON 媒体类型常量，便于子类引用。
     *
     * @return JSON 媒体类型
     */
    public static MediaType json() {
        return MediaType.APPLICATION_JSON;
    }
}
