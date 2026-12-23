package com.jinxu.mes.agent.adapter;

import lombok.Data;

import java.util.HashMap;
import java.util.Map;

/**
 * 单个能力插件（外部实现）的配置项，对应 {@code jinxu.mes.agents} 列表中的一个元素。
 *
 * <p>用于通过配置驱动方式注册 Java 之外的实现（HTTP 微服务 / 云函数 / LLM / Mock），
 * 使能力实现可插拔、无需改代码即可切换或替换。</p>
 */
@Data
public class AgentConfig {

    /** 能力码（取值见 com.jinxu.mes.agent.spi.AgentCapabilities） */
    private String capability;

    /** 提供者类型：local / http / cloud / llm / mock */
    private String provider;

    /** 契约版本（为空默认 1.0） */
    private String version;

    /** 服务地址（http / cloud / llm 使用） */
    private String endpoint;

    /** 调用协议（json，预留），为空默认 json */
    private String protocol;

    /** 认证方式（none / bearer / header / apikey），为空默认 none */
    private String auth;

    /** 认证凭据（token / apikey 值，仅服务端配置，不下发前端） */
    private Map<String, String> authConfig = new HashMap<>();

    /** 附加配置（超时、重试、模型名等） */
    private Map<String, Object> config = new HashMap<>();

    /** 绑定的功能开关码（为空表示不绑定档位开关，始终可用） */
    private String featureCode;

    /** 注册优先级，数值越大越优先被解析（同能力多实现时选高优先） */
    private int priority = 0;

    /** 是否启用；关闭后注册中心解析时剔除该实现 */
    private boolean enabled = true;
}
