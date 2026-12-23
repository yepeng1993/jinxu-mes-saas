package com.jinxu.mes.agent.core;

import com.fasterxml.jackson.databind.JsonNode;
import com.jinxu.mes.agent.spi.AgentCapabilities;
import com.jinxu.mes.agent.spi.AgentContext;
import org.springframework.stereotype.Component;

/**
 * 能力编排器：预置常用能力流水线。
 *
 * <p>将 A→B→C→D 的常见链路固化为命名流水线，业务侧无需关心各能力间的数据流转，
 * 仅传入初始 payload 即可拿到全链路产物。各能力实现仍可独立拔插。</p>
 */
@Component
public class AgentOrchestrator {

    private final AgentInvoker invoker;

    public AgentOrchestrator(AgentInvoker invoker) {
        this.invoker = invoker;
    }

    /**
     * A→B：图纸解析 → 套料排版 → 用料预算。
     *
     * @param ctx           上下文
     * @param initialPayload 初始入参
     * @return 执行结果
     */
    public PipelineResult drawingToBudget(AgentContext ctx, JsonNode initialPayload) {
        return AgentPipeline.create()
                .step(AgentCapabilities.DRAWING_PARSE)
                .step(AgentCapabilities.NESTING_LAYOUT)
                .step(AgentCapabilities.MATERIAL_BUDGET)
                .run(invoker, ctx, initialPayload);
    }

    /**
     * A→B→C：图纸解析 → 套料排版 → 用料预算 → 成本测算。
     *
     * @param ctx           上下文
     * @param initialPayload 初始入参
     * @return 执行结果
     */
    public PipelineResult drawingToCost(AgentContext ctx, JsonNode initialPayload) {
        return AgentPipeline.create()
                .step(AgentCapabilities.DRAWING_PARSE)
                .step(AgentCapabilities.NESTING_LAYOUT)
                .step(AgentCapabilities.MATERIAL_BUDGET)
                .step(AgentCapabilities.COST_ESTIMATE)
                .run(invoker, ctx, initialPayload);
    }

    /**
     * 全链路：图纸解析 → 套料排版 → 用料预算 → 成本测算 → 报价 → 工单。
     *
     * @param ctx           上下文
     * @param initialPayload 初始入参
     * @return 执行结果
     */
    public PipelineResult fullChain(AgentContext ctx, JsonNode initialPayload) {
        return AgentPipeline.create()
                .step(AgentCapabilities.DRAWING_PARSE)
                .step(AgentCapabilities.NESTING_LAYOUT)
                .step(AgentCapabilities.MATERIAL_BUDGET)
                .step(AgentCapabilities.COST_ESTIMATE)
                .step(AgentCapabilities.QUOTATION_GENERATE)
                .step(AgentCapabilities.PRODUCTION_TASK)
                .run(invoker, ctx, initialPayload);
    }
}
