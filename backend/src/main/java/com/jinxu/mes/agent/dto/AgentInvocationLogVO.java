package com.jinxu.mes.agent.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 能力调用日志 VO。
 */
@Data
@Schema(description = "能力调用日志")
public class AgentInvocationLogVO implements Serializable {

    private Long id;
    private String traceId;
    private String capability;
    private String provider;
    private String version;
    private String status;
    private Long costMs;
    private LocalDateTime createdAt;
}
