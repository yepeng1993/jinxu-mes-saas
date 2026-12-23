package com.jinxu.mes.agent.adapter;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.jinxu.mes.agent.spi.AgentContext;
import com.jinxu.mes.agent.spi.AgentCostMeta;
import com.jinxu.mes.agent.spi.AgentRequest;
import com.jinxu.mes.agent.spi.AgentResponse;
import com.jinxu.mes.agent.spi.AgentStatus;

/**
 * Mock 能力适配器：配置驱动的占位实现。
 *
 * <p>当目标外部能力（如云函数）尚未接入时，用 Mock 占位，保证底座链路完整可跑；
 * 待外部能力就绪，仅需切换配置 provider，无需改代码。</p>
 */
public class MockAgent extends AbstractExternalAgent {

    public MockAgent(AgentConfig config, AgentHttpSupport support) {
        super(config, support);
    }

    @Override
    public AgentResponse execute(AgentRequest input, AgentContext ctx) {
        ObjectNode payload = mapper.createObjectNode();
        payload.put("capability", capability());
        payload.put("mock", true);
        payload.put("message", "该能力以 Mock 占位，外部实现（云函数/微服务）接入后自动切换");
        if (input.getPayload() != null && !input.getPayload().isNull()) {
            payload.set("echo", input.getPayload());
        }
        return AgentResponse.builder()
                .status(AgentStatus.SUCCESS)
                .payload(payload)
                .cost(AgentCostMeta.builder().costMs(0L).resource(config.getProvider()).build())
                .build();
    }
}
