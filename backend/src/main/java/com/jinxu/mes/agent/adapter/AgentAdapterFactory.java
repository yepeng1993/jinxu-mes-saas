package com.jinxu.mes.agent.adapter;

import com.jinxu.mes.agent.spi.MesAgent;

/**
 * 能力适配器工厂。
 *
 * <p>按 {@link AgentConfig#getProvider()} 将外部能力配置转化为可执行的
 * {@link MesAgent} 实例。注册中心在启动时遍历 {@link AgentProperties}，
 * 通过各工厂创建实现并注册，实现「配置驱动 + 可插拔」。</p>
 */
public interface AgentAdapterFactory {

    /**
     * 工厂对应的提供者类型。
     *
     * @return provider 标识（local / http / cloud / llm / mock）
     */
    String provider();

    /**
     * 依据配置创建能力实现实例。
     *
     * @param config 能力配置
     * @return 能力实现
     */
    MesAgent<?, ?> create(AgentConfig config);
}
