package com.jinxu.mes.agent.adapter;

import com.jinxu.mes.agent.spi.MesAgent;
import org.springframework.stereotype.Component;

/**
 * LLM 能力适配器工厂（{@code provider=llm}）。
 */
@Component
public class LlmAgentAdapterFactory implements AgentAdapterFactory {

    private final AgentHttpSupport support;

    public LlmAgentAdapterFactory(AgentHttpSupport support) {
        this.support = support;
    }

    @Override
    public String provider() {
        return "llm";
    }

    @Override
    public MesAgent<?, ?> create(AgentConfig config) {
        return new LlmAgent(config, support);
    }
}
