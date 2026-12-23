package com.jinxu.mes.agent.dto;

import com.fasterxml.jackson.databind.JsonNode;
import com.jinxu.mes.agent.spi.Artifact;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 流水线执行结果 VO。
 */
@Data
@Schema(description = "流水线执行结果")
public class AgentPipelineVO implements Serializable {

    /** 是否整体成功 */
    private boolean success;

    /** 各步结果 */
    private List<AgentPipelineStepVO> steps = new ArrayList<>();

    /** 全部产物 */
    private List<Artifact> artifacts = new ArrayList<>();

    /** 末步结果 payload */
    private JsonNode finalPayload;
}
