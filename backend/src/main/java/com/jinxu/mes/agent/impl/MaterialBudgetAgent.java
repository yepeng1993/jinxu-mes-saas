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
 * 用料预算能力（material.budget）。
 *
 * <p>产物 B：基于图纸解析（A）的零件模型，结合板材规格与套料利用率，
 * 估算所需板材张数、用料重量与材料成本。</p>
 *
 * <p><b>与套料的关系</b>：流水线中 {@code nesting.layout} 先行产出真实排版张数与利用率，
 * 本能力优先消费（{@code calculation=layout}）；直接调用或未启用套料时，回落面积 × 经验
 * 利用率（{@code 0.78}）的估算逻辑（{@code calculation=estimate}）。</p>
 */
@AgentComponent("用料预算")
public class MaterialBudgetAgent extends AbstractLocalAgent<AgentRequest, AgentResponse> {

    /** 默认套料利用率（%），钣金排版经验值 */
    private static final double DEFAULT_NESTING_YIELD = 0.78;

    /** 默认板材密度（g/cm³），钢件近似值 */
    private static final double DEFAULT_DENSITY = 7.85;

    @Override
    protected String capabilityCode() {
        return AgentCapabilities.MATERIAL_BUDGET;
    }

    @Override
    protected String versionCode() {
        return "1.0";
    }

    @Override
    protected java.util.Set<String> dependsOn() {
        return java.util.Set.of(AgentCapabilities.DRAWING_PARSE);
    }

    @Override
    public AgentResponse execute(AgentRequest input, AgentContext ctx) {
        JsonNode payload = input.getPayload();
        // 上游：drawing.parse 的输出；若直接调用未带 parts，则退化为空预算
        JsonNode parts = AgentPayloads.childArray(payload, "parts");

        double sheetLength = AgentPayloads.num(payload, "sheetLengthMm");
        double sheetWidth = AgentPayloads.num(payload, "sheetWidthMm");
        double thickness = AgentPayloads.num(payload, "thicknessMm");
        double density = AgentPayloads.num(payload, "density");
        density = density > 0 ? density : DEFAULT_DENSITY;
        // 上游 nesting.layout 给出的真实排版张数与利用率；缺失时回落经验估算
        int layoutSheetCount = AgentPayloads.intVal(payload, "sheetCount");
        double layoutUtilization = AgentPayloads.num(payload, "nestingUtilization");
        boolean fromLayout = layoutSheetCount > 0 && layoutUtilization > 0;

        double yield = fromLayout ? layoutUtilization : AgentPayloads.num(payload, "nestingYield");
        yield = yield > 0 ? yield : DEFAULT_NESTING_YIELD;

        // 板材单张面积（mm²）与单张重量（kg）
        double sheetArea = sheetLength * sheetWidth;
        double sheetWeight = sheetArea * thickness * density / 1_000_000.0d;

        // 累计零件总面积（按数量）
        double partArea = 0D;
        for (JsonNode part : parts) {
            double area = AgentPayloads.num(part, "areaMm2");
            if (area <= 0) {
                area = AgentPayloads.num(part, "lengthMm") * AgentPayloads.num(part, "widthMm");
            }
            partArea += area * Math.max(1, AgentPayloads.intVal(part, "qty"));
        }

        // 有排样结果直接用真实张数；否则理论所需面积 / 利用率的实需面积向上取整
        int sheetCount;
        if (fromLayout) {
            sheetCount = layoutSheetCount;
        } else {
            double needArea = partArea / yield;
            sheetCount = sheetArea > 0 ? (int) Math.ceil(needArea / sheetArea) : 0;
        }
        double actualWeight = sheetWeight * sheetCount;

        ArrayNode items = AgentPayloads.array();
        ObjectNode item = AgentPayloads.object();
        item.put("materialType", "板材");
        item.put("thicknessMm", thickness);
        item.put("sheetLengthMm", sheetLength);
        item.put("sheetWidthMm", sheetWidth);
        item.put("sheetWeightKg", round4(sheetWeight));
        item.put("sheetCount", sheetCount);
        item.put("partAreaMm2", round2(partArea));
        item.put("nestingYield", round2(yield * 100.0d));
        items.add(item);

        ObjectNode result = AgentPayloads.object();
        result.set("items", items);
        result.put("sheetCount", sheetCount);
        result.put("totalWeightKg", round4(actualWeight));
        result.put("partAreaMm2", round2(partArea));
        result.put("nestingYield", round2(yield));
        result.put("calculation", fromLayout ? "layout" : "estimate");

        return AgentResponse.success(result);
    }

    private double round2(double v) {
        return Math.round(v * 100.0d) / 100.0d;
    }

    private double round4(double v) {
        return Math.round(v * 10000.0d) / 10000.0d;
    }
}
