package com.jinxu.mes.agent.adapter;

import com.jinxu.mes.agent.spi.MesAgent;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 本地（Java）能力适配器工厂。
 *
 * <p>将 {@code provider=local} 的配置解析为已注册的 Java 本地 Agent 实例；
 * Java 本地 Agent 由 {@link com.jinxu.mes.agent.core.AgentRegistry} 自动扫描注册，
 * 本工厂仅用于配置显式指定 local 时的查表复用。</p>
 */
@Component
public class LocalAgentAdapterFactory implements AgentAdapterFactory {

    private final List<MesAgent<?, ?>> localAgents;

    public LocalAgentAdapterFactory(List<MesAgent<?, ?>> localAgents) {
        this.localAgents = localAgents;
    }

    @Override
    public String provider() {
        return "local";
    }

    @Override
    public MesAgent<?, ?> create(AgentConfig config) {
        return localAgents.stream()
                .filter(a -> config.getCapability().equals(a.capability()))
                .findFirst()
                .orElse(null);
    }
}
