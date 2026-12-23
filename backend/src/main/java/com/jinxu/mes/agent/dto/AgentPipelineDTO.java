package com.jinxu.mes.agent.dto;

import com.fasterxml.jackson.databind.JsonNode;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serializable;

/**
 * 流水线执行请求。
 */
@Data
@Schema(description = "能力流水线执行请求")
public class AgentPipelineDTO implements Serializable {

    /** 流水线名：drawing-to-budget / drawing-to-cost / full-chain */
    @Schema(description = "流水线名", requiredMode = Schema.RequiredMode.REQUIRED,
            allowableValues = {"drawing-to-budget", "drawing-to-cost", "full-chain"})
    @NotBlank(message = "流水线名不能为空")
    private String pipelineName;

    /** 初始业务 payload */
    @Schema(description = "初始业务入参 JSON")
    private JsonNode payload;
}
