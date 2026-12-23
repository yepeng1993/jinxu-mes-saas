package com.jinxu.mes.agent.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.jinxu.mes.agent.core.support.AgentPayloads;
import com.jinxu.mes.agent.spi.AgentCapabilities;
import com.jinxu.mes.agent.spi.AgentComponent;
import com.jinxu.mes.agent.spi.AgentContext;
import com.jinxu.mes.agent.spi.AgentRequest;
import com.jinxu.mes.agent.spi.AgentResponse;

/**
 * 生产工单生成能力（production.task.generate）。
 *
 * <p>产物 D：基于图纸与用料预算，生成工单结构（计划数量、所需物料清单、
 * 工艺路线），供 MES 工单与领料流程消费。</p>
 */
@AgentComponent("生产工单生成")
public class ProductionTaskAgent extends AbstractLocalAgent<AgentRequest, AgentResponse> {

    @Override
    protected String capabilityCode() {
        return AgentCapabilities.PRODUCTION_TASK;
    }

    @Override
    protected String versionCode() {
        return "1.0";
    }

    @Override
    protected java.util.Set<String> dependsOn() {
        return java.util.Set.of(AgentCapabilities.MATERIAL_BUDGET);
    }

    @Override
    public AgentResponse execute(AgentRequest input, AgentContext ctx) {
        JsonNode payload = input.getPayload();

        int planQty = AgentPayloads.intVal(payload, "planQty");
        planQty = planQty > 0 ? planQty : 1;
        String productName = AgentPayloads.text(payload, "productName");

        // 所需板材：沿用用料预算（material.budget）产出的 items
        JsonNode budgetItems = AgentPayloads.childArray(payload, "items");
        ArrayNode materials = AgentPayloads.array();
        for (JsonNode item : budgetItems) {
            ObjectNode m = AgentPayloads.object();
            m.put("materialType", AgentPayloads.text(item, "materialType"));
            m.put("thicknessMm", AgentPayloads.num(item, "thicknessMm"));
            m.put("sheetCount", AgentPayloads.intVal(item, "sheetCount"));
            m.put("totalWeightKg", AgentPayloads.num(item, "sheetWeightKg")
                    * AgentPayloads.num(item, "sheetCount"));
            materials.add(m);
        }

        // 工艺路线（缺省钣金通用工序）
        ArrayNode processes = AgentPayloads.array();
        ObjectNode cut = AgentPayloads.object();
        cut.put("seq", 1);
        cut.put("name", "下料");
        processes.add(cut);
        ObjectNode bend = AgentPayloads.object();
        bend.put("seq", 2);
        bend.put("name", "折弯");
        processes.add(bend);
        ObjectNode weld = AgentPayloads.object();
        weld.put("seq", 3);
        weld.put("name", "焊接");
        processes.add(weld);
        ObjectNode paint = AgentPayloads.object();
        paint.put("seq", 4);
        paint.put("name", "表面处理");
        processes.add(paint);

        ObjectNode workOrder = AgentPayloads.object();
        workOrder.put("workOrderNo", "WO-" + System.currentTimeMillis());
        workOrder.put("productName", productName);
        workOrder.put("planQty", planQty);
        workOrder.set("materials", materials);
        workOrder.set("processRoute", processes);

        ObjectNode result = AgentPayloads.object();
        result.set("workOrder", workOrder);
        result.put("materialCount", materials.size());
        result.put("processCount", processes.size());

        return AgentResponse.success(result);
    }
}
