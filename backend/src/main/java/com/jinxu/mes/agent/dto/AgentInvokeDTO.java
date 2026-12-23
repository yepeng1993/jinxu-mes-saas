package com.jinxu.mes.agent.dto;

import com.fasterxml.jackson.databind.JsonNode;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serializable;

/**
 * 能力调用请求（单能力）。
 */
@Data
@Schema(description = "能力调用请求")
public class AgentInvokeDTO implements Serializable {

    /** 能力码（见 AgentCapabilities） */
    @Schema(description = "能力码，如 drawing.parse", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "能力码不能为空")
    private String capability;

    /** 期望契约版本，为空取最高兼容版本 */
    @Schema(description = "期望契约版本，可空")
    private String version;

    /** 业务 payload */
    @Schema(description = "业务入参 JSON，结构由能力码的 payload schema 决定")
    private JsonNode payload;

    /** 幂等键，重复调用复用上次结果 */
    @Schema(description = "幂等键，可空")
    private String idempotencyKey;
}
