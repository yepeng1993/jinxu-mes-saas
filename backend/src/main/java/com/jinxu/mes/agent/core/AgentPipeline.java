package com.jinxu.mes.agent.core;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.jinxu.mes.agent.core.support.AgentPayloads;
import com.jinxu.mes.agent.spi.AgentContext;
import com.jinxu.mes.agent.spi.AgentRequest;
import com.jinxu.mes.agent.spi.AgentResponse;
import com.jinxu.mes.agent.spi.AgentStatus;
import com.jinxu.mes.agent.spi.Artifact;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * 能力流水线：将多个能力按序编排，前一步产物作为后一步入参。
 *
 * <p>典型场景：图纸上传 → A 解析 → B 用料 → C 成本 → 报价 → D 工单，
 * 各能力独立可拔插，流水线只规定顺序与数据流向。</p>
 *
 * <p>某步返回 {@link AgentStatus#FAIL} 时终止后续步骤（无继续意义）。</p>
 */
@Slf4j
public class AgentPipeline {

    /** 单步：能力码 + 由上一步响应构造下一步请求的函数 */
    private record Step(String capability, Function<AgentResponse, AgentRequest> requestBuilder) {
    }

    private final List<Step> steps = new ArrayList<>();

    private AgentPipeline() {
    }

    /**
     * 新建空流水线。
     *
     * @return 流水线
     */
    public static AgentPipeline create() {
        return new AgentPipeline();
    }

    /**
     * 追加一步（payload 透传）。
     *
     * @param capability 能力码
     * @return 本流水线
     */
    public AgentPipeline step(String capability) {
        return step(capability, resp -> AgentRequest.builder().capability(capability).payload(resp.getPayload()).build());
    }

    /**
     * 追加一步（自定义入参构造）。
     *
     * @param capability    能力码
     * @param requestBuilder 由上一步响应构造下一步请求
     * @return 本流水线
     */
    public AgentPipeline step(String capability, Function<AgentResponse, AgentRequest> requestBuilder) {
        steps.add(new Step(capability, requestBuilder));
        return this;
    }

    /**
     * 执行流水线。
     *
     * @param invoker       执行器
     * @param ctx           上下文
     * @param initialPayload 初始入参
     * @return 执行结果
     */
    public PipelineResult run(AgentInvoker invoker, AgentContext ctx, JsonNode initialPayload) {
        PipelineResult result = new PipelineResult();
        result.setSuccess(true);
        // 累积上下文：初始入参 + 各步产物持续合并，后续步骤始终可见全部上游字段
        ObjectNode accumulator = AgentPayloads.object();
        if (initialPayload != null && initialPayload.isObject()) {
            accumulator.setAll((ObjectNode) initialPayload);
        }
        AgentResponse prev = AgentResponse.builder().status(AgentStatus.SUCCESS).payload(accumulator.deepCopy()).build();

        for (Step step : steps) {
            AgentRequest request = step.requestBuilder().apply(prev);
            if (request.getCapability() == null) {
                request.setCapability(step.capability());
            }
            // 以累积上下文作为本步入参，保证中途字段不丢失
            request.setPayload(accumulator.deepCopy());
            AgentResponse response = invoker.invoke(request, ctx);
            result.addStep(new StepResult(step.capability(), response));
            if (response.getArtifacts() != null) {
                result.getArtifacts().addAll(response.getArtifacts());
            }
            if (response.getStatus() == AgentStatus.FAIL) {
                result.setSuccess(false);
                result.setFinalPayload(response.getPayload());
                log.warn("流水线在能力[{}]处终止，状态 FAIL", step.capability());
                break;
            }
            // 合并本步产物到累积上下文
            if (response.getPayload() != null && response.getPayload().isObject()) {
                accumulator.setAll((ObjectNode) response.getPayload());
            }
            prev = response;
        }
        result.setFinalPayload(accumulator.deepCopy());
        return result;
    }
}
