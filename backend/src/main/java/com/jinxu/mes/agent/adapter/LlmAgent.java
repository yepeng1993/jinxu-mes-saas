package com.jinxu.mes.agent.adapter;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.jinxu.mes.agent.spi.AgentContext;
import com.jinxu.mes.agent.spi.AgentCostMeta;
import com.jinxu.mes.agent.spi.AgentRequest;
import com.jinxu.mes.agent.spi.AgentResponse;
import com.jinxu.mes.agent.spi.AgentStatus;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.client.RestClientException;

/**
 * LLM 能力适配器：将业务 payload 组装为提示词，调用大模型接口，解析文本结果为 payload。
 *
 * <p>用于少量需要自然语言理解/生成的辅助能力。请求体：{@code {model, prompt, payload}}；
 * 响应体兼容 OpenAI 风格 {@code {choices:[{message:{content}}]}} 与简化 {@code {result}}。
 * 解析出的文本若为 JSON 则作为 payload，否则作为纯文本 payload。</p>
 */
@Slf4j
public class LlmAgent extends AbstractExternalAgent {

    public LlmAgent(AgentConfig config, AgentHttpSupport support) {
        super(config, support);
    }

    @Override
    public AgentResponse execute(AgentRequest input, AgentContext ctx) {
        long start = System.currentTimeMillis();
        ObjectNode body = mapper.createObjectNode();
        body.put("model", String.valueOf(config.getConfig().getOrDefault("model", "")));
        body.put("prompt", String.valueOf(config.getConfig().getOrDefault("promptTemplate", "")));
        body.set("payload", input.getPayload());

        try {
            JsonNode resp = support.client(config).post()
                    .uri(config.getEndpoint())
                    .contentType(AgentHttpSupport.json())
                    .headers(h -> support.authHeaders(config).forEach(h::add))
                    .body(body)
                    .retrieve()
                    .body(JsonNode.class);
            long costMs = System.currentTimeMillis() - start;
            JsonNode content = extractContent(resp);
            int tokens = resp == null ? 0 : resp.path("usage").path("total_tokens").asInt(0);
            return AgentResponse.builder()
                    .status(AgentStatus.SUCCESS)
                    .payload(parseOrText(content))
                    .cost(AgentCostMeta.builder().costMs(costMs).tokens(tokens).resource(config.getProvider()).build())
                    .build();
        } catch (RestClientException e) {
            log.error("能力[{}] LLM 调用失败, endpoint={}", capability(), config.getEndpoint(), e);
            return AgentResponse.builder()
                    .status(AgentStatus.FAIL)
                    .payload(errorPayload(e.getMessage()))
                    .cost(AgentCostMeta.builder().costMs(System.currentTimeMillis() - start).resource(config.getProvider()).build())
                    .build();
        }
    }

    private JsonNode extractContent(JsonNode resp) {
        if (resp == null || resp.isNull()) {
            return null;
        }
        JsonNode choices = resp.path("choices");
        if (choices.isArray() && !choices.isEmpty()) {
            return choices.get(0).path("message").path("content");
        }
        return resp.path("result");
    }

    /**
     * 若文本为 JSON 则解析为对象节点，否则包装为文本字段。
     *
     * @param content 文本内容
     * @return payload 节点
     */
    private JsonNode parseOrText(JsonNode content) {
        if (content == null || content.isNull()) {
            return mapper.createObjectNode();
        }
        String text = content.asText("");
        try {
            return mapper.readTree(text);
        } catch (Exception e) {
            ObjectNode node = mapper.createObjectNode();
            node.put("text", text);
            return node;
        }
    }
}
