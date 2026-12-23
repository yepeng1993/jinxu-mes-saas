package com.jinxu.mes.agent.adapter;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.jinxu.mes.agent.spi.AgentContext;
import com.jinxu.mes.agent.spi.AgentCostMeta;
import com.jinxu.mes.agent.spi.AgentRequest;
import com.jinxu.mes.agent.spi.AgentResponse;
import com.jinxu.mes.agent.spi.AgentStatus;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.client.RestClientException;

/**
 * 云函数能力适配器：提交任务 → 轮询结果。
 *
 * <p>用于对接容器镜像型 Serverless（如自建 Python 套料云函数）：
 * 先 POST 提交，返回 {@code taskId}；再按 {@code pollIntervalMs} 轮询结果地址，
 * 直到 {@code SUCCESS/FAIL} 或超时。若提交响应直接携带 payload（同步式），则直接返回。</p>
 *
 * <p>配置项：{@code pollIntervalMs}（轮询间隔，默认 1000）、{@code maxPollMs}（最大轮询时长，默认 60000）、
 * {@code resultPath}（结果地址模板，默认 {@code /result/{taskId}}）。</p>
 */
@Slf4j
public class CloudAgent extends AbstractExternalAgent {

    private static final String DEFAULT_RESULT_PATH = "/result/{taskId}";

    public CloudAgent(AgentConfig config, AgentHttpSupport support) {
        super(config, support);
    }

    @Override
    public AgentResponse execute(AgentRequest input, AgentContext ctx) {
        long maxPollMs = longConfig("maxPollMs", 60_000L);
        long pollIntervalMs = longConfig("pollIntervalMs", 1_000L);
        String resultPath = String.valueOf(config.getConfig().getOrDefault("resultPath", DEFAULT_RESULT_PATH));

        long start = System.currentTimeMillis();
        try {
            JsonNode submit = support.client(config).post()
                    .uri(config.getEndpoint())
                    .contentType(AgentHttpSupport.json())
                    .headers(h -> support.authHeaders(config).forEach(h::add))
                    .body(buildSubmitBody(input))
                    .retrieve()
                    .body(JsonNode.class);

            // 提交即返回完整结果（同步式云函数），直接透传
            String taskId = submit == null ? null : submit.path("taskId").asText(null);
            if (taskId == null || taskId.isEmpty()) {
                return HttpAgent.mapResponseStatic(submit, System.currentTimeMillis() - start, config.getProvider());
            }

            return pollResult(taskId, resultPath, maxPollMs, pollIntervalMs, System.currentTimeMillis() - start);
        } catch (RestClientException e) {
            log.error("能力[{}]云函数提交失败, endpoint={}", capability(), config.getEndpoint(), e);
            return AgentResponse.builder()
                    .status(AgentStatus.FAIL)
                    .payload(errorPayload(e.getMessage()))
                    .cost(AgentCostMeta.builder().costMs(System.currentTimeMillis() - start).resource(config.getProvider()).build())
                    .build();
        }
    }

    private AgentResponse pollResult(String taskId, String resultPath, long maxPollMs, long pollIntervalMs, long start) {
        long deadline = System.currentTimeMillis() + maxPollMs;
        while (System.currentTimeMillis() < deadline) {
            try {
                JsonNode resp = support.client(config).get()
                        .uri(resultPath, taskId)
                        .headers(h -> support.authHeaders(config).forEach(h::add))
                        .retrieve()
                        .body(JsonNode.class);
                String status = resp == null ? "" : resp.path("status").asText("").toUpperCase();
                if ("SUCCESS".equals(status) || "FAIL".equals(status)) {
                    return HttpAgent.mapResponseStatic(resp, System.currentTimeMillis() - start, config.getProvider());
                }
            } catch (RestClientException e) {
                log.warn("能力[{}]云函数结果轮询异常, taskId={}", capability(), taskId, e);
            }
            try {
                Thread.sleep(pollIntervalMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        return AgentResponse.builder()
                .status(AgentStatus.FAIL)
                .payload(errorPayload("云函数执行超时"))
                .cost(AgentCostMeta.builder().costMs(System.currentTimeMillis() - start).resource(config.getProvider()).build())
                .build();
    }

    private ObjectNode buildSubmitBody(AgentRequest input) {
        ObjectNode body = mapper.createObjectNode();
        body.set("payload", input.getPayload());
        body.put("traceId", input.getTraceId() != null ? input.getTraceId() : java.util.UUID.randomUUID().toString());
        if (input.getTenantId() != null) {
            body.put("tenantId", input.getTenantId());
        }
        return body;
    }

    private long longConfig(String key, long defaultValue) {
        Object v = config.getConfig().get(key);
        if (v instanceof Number n) {
            return n.longValue();
        }
        if (v != null) {
            try {
                return Long.parseLong(v.toString());
            } catch (NumberFormatException ignored) {
                // 回退默认
            }
        }
        return defaultValue;
    }
}
