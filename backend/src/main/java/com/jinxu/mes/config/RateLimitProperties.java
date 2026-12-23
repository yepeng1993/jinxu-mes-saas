package com.jinxu.mes.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 限流 / 反爬配置（前缀 jinxu.mes.rate-limit）
 * <p>所有阈值均可通过 application.yml 或环境变量调整，不写死在代码里。</p>
 */
@Data
@Component
@ConfigurationProperties(prefix = "jinxu.mes.rate-limit")
public class RateLimitProperties {

    /** 总开关：false 时整体关闭限流与请求头校验 */
    private boolean enabled = true;

    /** 单 IP 每分钟最大请求数（普通接口） */
    private int globalPerMinute = 300;

    /** 单 IP 每分钟最大登录请求数 */
    private int loginPerMinute = 10;

    /** 登录连续失败次数阈值（达到即锁定） */
    private int loginFailThreshold = 5;

    /** 登录锁定时长（分钟） */
    private int loginLockMinutes = 15;

    /** 是否校验自定义请求头（反爬轻量层） */
    private boolean clientHeaderCheck = true;

    /** 自定义请求头名称 */
    private String clientHeaderName = "X-Client";

    /** 自定义请求头期望值 */
    private String clientHeaderValue = "web";

    /**
     * 是否采信转发头（X-Real-IP / X-Forwarded-For）中声明的客户端 IP。
     * <p>仅当请求来源（remoteAddr）命中 {@link #trustedProxies} 时才采信，
     * 否则一律以真实来源 IP 计数，避免客户端伪造转发头绕过限流。</p>
     */
    private boolean trustForwardedIp = true;

    /**
     * 受信任的代理地址（支持单个 IP 或 CIDR），例如入口 Nginx 所在网段。
     * <p>默认覆盖本机与常见内网/Docker 网段；生产环境应显式配置为实际代理地址。</p>
     */
    private List<String> trustedProxies = new ArrayList<>(
            List.of("127.0.0.1", "::1", "172.16.0.0/12", "10.0.0.0/8", "192.168.0.0/16"));
}
