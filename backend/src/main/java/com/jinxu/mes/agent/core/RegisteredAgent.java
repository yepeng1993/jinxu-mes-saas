package com.jinxu.mes.agent.core;

import com.jinxu.mes.agent.adapter.AgentConfig;
import com.jinxu.mes.agent.spi.MesAgent;
import lombok.Data;

/**
 * 已注册的能力实现（含来源、版本、优先级、绑定功能开关）。
 */
@Data
public class RegisteredAgent {

    /** 能力实现 */
    private MesAgent<?, ?> agent;

    /** 提供者类型：local / http / cloud / llm / mock */
    private String provider;

    /** 契约版本 */
    private String version;

    /** 注册优先级，数值越大越优先 */
    private int priority;

    /** 绑定的功能开关码（为空表示不绑定档位开关） */
    private String featureCode;

    /** 配置项（外部实现携带，用于管理端持久化与审计；本地实现为空） */
    private AgentConfig config;

    /**
     * 构造注册项（无配置）。
     *
     * @param agent     能力实现
     * @param provider  提供者
     * @param version   版本
     * @param priority  优先级
     * @param featureCode 功能开关码
     */
    public RegisteredAgent(MesAgent<?, ?> agent, String provider, String version, int priority, String featureCode) {
        this(agent, provider, version, priority, featureCode, null);
    }

    /**
     * 构造注册项（带配置）。
     *
     * @param agent     能力实现
     * @param provider  提供者
     * @param version   版本
     * @param priority  优先级
     * @param featureCode 功能开关码
     * @param config    配置项
     */
    public RegisteredAgent(MesAgent<?, ?> agent, String provider, String version, int priority, String featureCode, AgentConfig config) {
        this.agent = agent;
        this.provider = provider;
        this.version = version;
        this.priority = priority;
        this.featureCode = featureCode;
        this.config = config;
    }

    /**
     * 是否功能开关通过（未绑定开关视为通过）。
     *
     * @param enabledFeatures 租户已开启的功能码集合
     * @return {@code true} 通过
     */
    public boolean featurePass(java.util.Set<String> enabledFeatures) {
        return featureCode == null || featureCode.isEmpty() || enabledFeatures.contains(featureCode);
    }
}
