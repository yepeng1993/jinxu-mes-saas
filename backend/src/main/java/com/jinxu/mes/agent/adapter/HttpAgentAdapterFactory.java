package com.jinxu.mes.agent.adapter;

import com.jinxu.mes.agent.spi.MesAgent;
import org.springframework.stereotype.Component;

/**
 * HTTP 微服务能力适配器工厂（{@code provider=http}）。
 */
@Component
public class HttpAgentAdapterFactory implements AgentAdapterFactory {

    private final AgentHttpSupport support;

    public HttpAgentAdapterFactory(AgentHttpSupport support) {
        this.support = support;
    }

    @Override
    public String provider() {
        return "http";
    }

    @Override
    public MesAgent<?, ?> create(AgentConfig config) {
        return new HttpAgent(config, support);
    }
}
