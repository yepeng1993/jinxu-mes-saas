package com.jinxu.mes.agent.core;

import com.fasterxml.jackson.databind.JsonNode;
import com.jinxu.mes.agent.spi.Artifact;
import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 流水线执行结果。
 */
@Data
public class PipelineResult implements Serializable {

    /** 各步执行结果（按执行顺序） */
    private List<StepResult> steps = new ArrayList<>();

    /** 全部产物 */
    private List<Artifact> artifacts = new ArrayList<>();

    /** 最终 payload（末步结果） */
    private JsonNode finalPayload;

    /** 是否整体成功 */
    private boolean success;

    /** 追加一步结果。 */
    public void addStep(StepResult step) {
        steps.add(step);
    }
}
