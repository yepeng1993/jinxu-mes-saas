package com.jinxu.mes.agent.adapter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.jinxu.mes.agent.spi.AgentContext;
import com.jinxu.mes.agent.spi.AgentMeta;
import com.jinxu.mes.agent.spi.AgentRequest;
import com.jinxu.mes.agent.spi.AgentResponse;
import com.jinxu.mes.agent.spi.MesAgent;
import lombok.extern.slf4j.Slf4j;

/**
 * 外部能力实现基类：持有配置并提供统一的 capability/version/meta/available。
 *
 * <p>HTTP / 云函数 / LLM / Mock 等由配置驱动的实现均继承本类，
 * 仅需覆写 {@link #execute} 的传输细节。</p>
 */
@Slf4j
public abstract class AbstractExternalAgent implements MesAgent<AgentRequest, AgentResponse> {

    protected final AgentConfig config;
    protected final AgentHttpSupport support;
    protected final ObjectMapper mapper;

    protected AbstractExternalAgent(AgentConfig config, AgentHttpSupport support) {
        this.config = config;
        this.support = support;
        this.mapper = support.mapper();
    }

    @Override
    public String capability() {
        return config.getCapability();
    }

    @Override
    public String version() {
        return config.getVersion() == null ? "1.0" : config.getVersion();
    }

    @Override
    public AgentMeta meta() {
        return AgentMeta.builder().timeoutMs(support.timeout(config)).build();
    }

    @Override
    public boolean available() {
        return config.isEnabled();
    }

    /**
     * 构造错误结果 payload（供失败响应携带）。
     *
     * @param message 错误信息
     * @return 错误 payload
     */
    protected ObjectNode errorPayload(String message) {
        ObjectNode node = mapper.createObjectNode();
        node.put("error", message);
        return node;
    }
}
