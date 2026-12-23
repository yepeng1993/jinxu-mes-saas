package com.jinxu.mes.agent.adapter;

import com.jinxu.mes.agent.spi.MesAgent;
import org.springframework.stereotype.Component;

/**
 * Mock 能力适配器工厂（{@code provider=mock}）。
 *
 * <p>用于外部能力（云函数等）尚未接入时的占位，保证底座链路完整。</p>
 */
@Component
public class MockAgentAdapterFactory implements AgentAdapterFactory {

    private final AgentHttpSupport support;

    public MockAgentAdapterFactory(AgentHttpSupport support) {
        this.support = support;
    }

    @Override
    public String provider() {
        return "mock";
    }

    @Override
    public MesAgent<?, ?> create(AgentConfig config) {
        return new MockAgent(config, support);
    }
}
