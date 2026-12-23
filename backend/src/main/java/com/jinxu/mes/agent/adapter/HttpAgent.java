package com.jinxu.mes.agent.adapter;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.jinxu.mes.agent.spi.AgentContext;
import com.jinxu.mes.agent.spi.AgentRequest;
import com.jinxu.mes.agent.spi.AgentResponse;
import com.jinxu.mes.agent.spi.AgentStatus;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.client.RestClientException;

/**
 * HTTP 微服务能力适配器：将能力调用转为对外部 HTTP 服务的 POST 调用。
 *
 * <p>请求体：{@code {payload, traceId, tenantId}}；
 * 响应体约定：{@code {status, payload, warnings}}，未携带则按成功兜底。</p>
 *
 * <p>用于对接 Python 套料微服务等自建服务（当前云函数未接入，配置就绪后即生效）。</p>
 */
@Slf4j
public class HttpAgent extends AbstractExternalAgent {

    public HttpAgent(AgentConfig config, AgentHttpSupport support) {
        super(config, support);
    }

    @Override
    public AgentResponse execute(AgentRequest input, AgentContext ctx) {
        ObjectNode body = mapper.createObjectNode();
        body.set("payload", input.getPayload());
        body.put("traceId", input.getTraceId() != null ? input.getTraceId() : java.util.UUID.randomUUID().toString());
        if (input.getTenantId() != null) {
            body.put("tenantId", input.getTenantId());
        }

        long start = System.currentTimeMillis();
        try {
            JsonNode resp = support.client(config).post()
                    .uri(config.getEndpoint())
                    .contentType(AgentHttpSupport.json())
                    .headers(h -> support.authHeaders(config).forEach(h::add))
                    .body(body)
                    .retrieve()
                    .body(JsonNode.class);
            long costMs = System.currentTimeMillis() - start;
            return mapResponse(resp, costMs);
        } catch (RestClientException e) {
            long costMs = System.currentTimeMillis() - start;
            log.error("能力[{}] HTTP 调用失败, endpoint={}", capability(), config.getEndpoint(), e);
            return AgentResponse.builder()
                    .status(AgentStatus.FAIL)
                    .payload(errorPayload(e.getMessage()))
                    .cost(com.jinxu.mes.agent.spi.AgentCostMeta.builder().costMs(costMs).resource(config.getProvider()).build())
                    .build();
        }
    }

    /**
     * 解析外部响应为统一响应信封（静态版，供云函数等复用）。
     *
     * @param resp       外部响应
     * @param costMs     耗时
     * @param provider    提供者
     * @return 统一响应
     */
    public static AgentResponse mapResponseStatic(JsonNode resp, long costMs, String provider) {
        if (resp == null || resp.isNull()) {
            return AgentResponse.builder()
                    .status(AgentStatus.SUCCESS)
                    .cost(com.jinxu.mes.agent.spi.AgentCostMeta.builder().costMs(costMs).resource(provider).build())
                    .build();
        }
        String status = resp.path("status").asText("SUCCESS");
        java.util.List<String> warnings = new java.util.ArrayList<>();
        resp.path("warnings").forEach(w -> warnings.add(w.asText()));
        return AgentResponse.builder()
                .status("FAIL".equalsIgnoreCase(status) ? AgentStatus.FAIL
                        : "NEED_CONFIRM".equalsIgnoreCase(status) ? AgentStatus.NEED_CONFIRM
                        : AgentStatus.SUCCESS)
                .payload(resp.path("payload"))
                .warnings(warnings)
                .cost(com.jinxu.mes.agent.spi.AgentCostMeta.builder().costMs(costMs).resource(provider).build())
                .build();
    }

    /**
     * 解析外部响应为统一响应信封。
     *
     * @param resp    外部响应
     * @param costMs  耗时
     * @return 统一响应
     */
    protected AgentResponse mapResponse(JsonNode resp, long costMs) {
        return mapResponseStatic(resp, costMs, config.getProvider());
    }
}
