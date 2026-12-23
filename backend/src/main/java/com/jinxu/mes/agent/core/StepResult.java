package com.jinxu.mes.agent.core;

import com.jinxu.mes.agent.spi.AgentRequest;
import com.jinxu.mes.agent.spi.AgentResponse;
import com.jinxu.mes.agent.spi.Artifact;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 流水线单步执行结果。
 */
@Data
@AllArgsConstructor
public class StepResult implements Serializable {

    /** 能力码 */
    private String capability;

    /** 该步响应 */
    private AgentResponse response;
}
