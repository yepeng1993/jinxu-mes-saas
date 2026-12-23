package com.jinxu.mes.agent.dto;

import com.fasterxml.jackson.databind.JsonNode;
import com.jinxu.mes.agent.spi.AgentCostMeta;
import com.jinxu.mes.agent.spi.Artifact;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 能力调用响应（对外 VO，避免直接暴露 SPI 层响应对象）。
 */
@Data
@Schema(description = "能力调用响应")
public class AgentInvokeVO implements Serializable {

    /** 调用状态：SUCCESS / NEED_CONFIRM / FAIL */
    private String status;

    /** 结果 payload */
    private JsonNode payload;

    /** 产物文件 */
    private List<Artifact> artifacts = new ArrayList<>();

    /** 告警提示 */
    private List<String> warnings = new ArrayList<>();

    /** 成本/资源元数据 */
    private AgentCostMeta cost;
}
