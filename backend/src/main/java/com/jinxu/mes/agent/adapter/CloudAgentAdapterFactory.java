package com.jinxu.mes.agent.adapter;

import com.jinxu.mes.agent.spi.MesAgent;
import org.springframework.stereotype.Component;

/**
 * 云函数能力适配器工厂（{@code provider=cloud}）。
 */
@Component
public class CloudAgentAdapterFactory implements AgentAdapterFactory {

    private final AgentHttpSupport support;

    public CloudAgentAdapterFactory(AgentHttpSupport support) {
        this.support = support;
    }

    @Override
    public String provider() {
        return "cloud";
    }

    @Override
    public MesAgent<?, ?> create(AgentConfig config) {
        return new CloudAgent(config, support);
    }
}
