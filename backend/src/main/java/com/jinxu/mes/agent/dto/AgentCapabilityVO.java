package com.jinxu.mes.agent.dto;

import lombok.Data;

import java.io.Serializable;
import java.util.Set;

/**
 * 能力清单项（供管理端/前端展示能力与可用实现）。
 */
@Data
public class AgentCapabilityVO implements Serializable {

    /** 能力码 */
    private String capability;

    /** 契约版本 */
    private String version;

    /** 提供者类型：local / http / cloud / llm / mock */
    private String provider;

    /** 优先级 */
    private Integer priority;

    /** 绑定功能开关码 */
    private String featureCode;

    /** 是否异步 */
    private Boolean async;

    /** 超时（毫秒） */
    private Long timeoutMs;

    /** 依赖的上游能力码 */
    private Set<String> dependsOn;
}
