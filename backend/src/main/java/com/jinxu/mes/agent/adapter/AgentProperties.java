package com.jinxu.mes.agent.adapter;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * 能力插件（Agent）配置。
 *
 * <p>配置驱动方式注册外部能力实现（HTTP 微服务 / 云函数 / LLM / Mock）。
 * Java 本地实现（{@code @AgentComponent}）由注册中心自动扫描注册，无需在此配置。</p>
 *
 * <p>示例：</p>
 * <pre>{@code
 * jinxu:
 *   mes:
 *     agents:
 *       - capability: material.budget
 *         provider: http
 *         endpoint: http://nesting-svc:8000/api/v1/budget
 *         timeout-ms: 30000
 *         feature-code: NESTING
 *         priority: 10
 * }</pre>
 */
@Data
@ConfigurationProperties(prefix = "jinxu.mes.agents")
public class AgentProperties {

    /** 外部能力实现配置列表 */
    private List<AgentConfig> list = new ArrayList<>();
}
