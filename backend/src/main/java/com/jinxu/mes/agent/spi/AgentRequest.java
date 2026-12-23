package com.jinxu.mes.agent.spi;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 能力请求信封（统一入参契约）。
 *
 * <p>业务 payload 放 {@link #payload}，具体格式由能力码的 payload schema 约束；
 * 跨能力传递的产物也经由 payload 承载，避免每个能力自定义入参对象。</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgentRequest implements Serializable {

    /** 目标能力码（取值见 {@link AgentCapabilities}） */
    private String capability;

    /** 期望的契约版本（为空则由注册中心选当前最高兼容版本） */
    private String version;

    /** 租户 ID（多租户隔离） */
    private Long tenantId;

    /** 操作人 ID（用于留痕与成本归属） */
    private Long userId;

    /** 追踪 ID，贯穿链路日志；为空时由调用方生成 */
    private String traceId;

    /** 幂等键，重复请求直接复用上次结果 */
    private String idempotencyKey;

    /** 业务 payload（JSON） */
    private JsonNode payload;

    /**
     * 构造一个最小入参请求。
     *
     * @param capability 能力码
     * @param payload    业务 payload
     * @return 请求信封
     */
    public static AgentRequest of(String capability, JsonNode payload) {
        return AgentRequest.builder().capability(capability).payload(payload).build();
    }
}
