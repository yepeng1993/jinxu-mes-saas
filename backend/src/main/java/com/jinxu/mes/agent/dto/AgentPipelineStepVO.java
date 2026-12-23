package com.jinxu.mes.agent.dto;

import com.fasterxml.jackson.databind.JsonNode;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

/**
 * 流水线单步结果 VO。
 */
@Data
@Schema(description = "流水线单步结果")
public class AgentPipelineStepVO implements Serializable {

    /** 能力码 */
    private String capability;

    /** 该步状态 */
    private String status;

    /** 该步结果 payload */
    private JsonNode payload;
}
