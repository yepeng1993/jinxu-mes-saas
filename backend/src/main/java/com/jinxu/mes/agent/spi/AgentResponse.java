package com.jinxu.mes.agent.spi;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 能力响应信封（统一出参契约）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgentResponse implements Serializable {

    /** 调用状态 */
    @Builder.Default
    private AgentStatus status = AgentStatus.SUCCESS;

    /** 结果 payload（JSON） */
    private JsonNode payload;

    /** 产物文件（图纸、方案图、报价单等，供前端直接预览/下载） */
    @Builder.Default
    private List<Artifact> artifacts = new ArrayList<>();

    /** 告警信息（不阻断执行但需提示用户） */
    @Builder.Default
    private List<String> warnings = new ArrayList<>();

    /** 成本/资源消耗元数据 */
    private AgentCostMeta cost;

    /**
     * 成功响应。
     *
     * @param payload 结果 payload
     * @return 响应信封
     */
    public static AgentResponse success(JsonNode payload) {
        return AgentResponse.builder().status(AgentStatus.SUCCESS).payload(payload).build();
    }

    /**
     * 需人工确认的响应。
     *
     * @param payload  结果 payload
     * @param warnings 提示信息
     * @return 响应信封
     */
    public static AgentResponse needConfirm(JsonNode payload, List<String> warnings) {
        return AgentResponse.builder()
                .status(AgentStatus.NEED_CONFIRM)
                .payload(payload)
                .warnings(warnings == null ? new ArrayList<>() : warnings)
                .build();
    }

    /**
     * 失败响应。
     *
     * @param payload 错误信息 payload
     * @return 响应信封
     */
    public static AgentResponse fail(JsonNode payload) {
        return AgentResponse.builder().status(AgentStatus.FAIL).payload(payload).build();
    }
}
