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
 * 图纸解析能力（drawing.parse）。
 *
 * <p>产物 A：将图纸结构化信息（零件清单 + 尺寸）解析为统一零件模型，
 * 计算单件面积与重量，供用料预算（B）等下游能力消费。</p>
 *
 * <p>本地 Java 实现，确定性计算，无需外部依赖。</p>
 */
@AgentComponent("图纸解析")
public class DrawingParseAgent extends AbstractLocalAgent<AgentRequest, AgentResponse> {

    /** 默认板材密度（g/cm³），钢件近似值 */
    private static final double DEFAULT_DENSITY = 7.85;

    @Override
    protected String capabilityCode() {
        return AgentCapabilities.DRAWING_PARSE;
    }

    @Override
    protected String versionCode() {
        return "1.0";
    }

    @Override
    public AgentResponse execute(AgentRequest input, AgentContext ctx) {
        JsonNode payload = input.getPayload();
        JsonNode parts = AgentPayloads.childArray(payload, "parts");

        ArrayNode parsed = AgentPayloads.array();
        double totalWeight = 0D;
        int totalParts = 0;

        for (JsonNode part : parts) {
            ObjectNode item = AgentPayloads.object();
            item.put("name", AgentPayloads.text(part, "name"));
            item.put("qty", AgentPayloads.intVal(part, "qty"));
            double length = AgentPayloads.num(part, "lengthMm");
            double width = AgentPayloads.num(part, "widthMm");
            double thickness = AgentPayloads.num(part, "thicknessMm");
            // 零件未单独给板厚时回退图纸级板厚
            if (thickness <= 0) {
                thickness = AgentPayloads.num(payload, "thicknessMm");
            }

            // 轮廓（异形件）：透传给套料，面积按多边形鞋带公式计算（扣除内孔）
            JsonNode outer = part.path("outer");
            boolean hasOuter = outer.isArray() && outer.size() >= 3;
            double area;
            if (hasOuter) {
                area = polygonArea(outer);
                for (JsonNode hole : AgentPayloads.childArray(part, "holes")) {
                    area -= polygonArea(hole);
                }
                area = Math.max(area, 0D);
                double[] bbox = bboxOf(outer);
                length = length > 0 ? length : bbox[0];
                width = width > 0 ? width : bbox[1];
                item.set("outer", outer.deepCopy());
                item.set("holes", part.path("holes").isArray() ? part.path("holes") : AgentPayloads.array());
            } else {
                area = length * width;
            }

            item.put("lengthMm", length);
            item.put("widthMm", width);
            item.put("thicknessMm", thickness);
            item.put("material", AgentPayloads.text(part, "material"));

            // 面积（mm²）与单件重量（kg）
            double density = AgentPayloads.num(part, "density");
            density = density > 0 ? density : DEFAULT_DENSITY;
            double unitWeight = area * thickness * density / 1_000_000.0d;
            item.put("areaMm2", round2(area));
            item.put("unitWeightKg", round4(unitWeight));

            int qty = AgentPayloads.intVal(part, "qty");
            qty = qty > 0 ? qty : 1;
            totalParts += qty;
            totalWeight += unitWeight * qty;
            parsed.add(item);
        }

        ObjectNode result = AgentPayloads.object();
        result.set("parts", parsed);
        result.put("totalParts", totalParts);
        result.put("totalWeightKg", round4(totalWeight));
        result.put("drawingName", AgentPayloads.text(payload, "drawingName"));

        return AgentResponse.success(result);
    }

    /** 多边形面积（mm²，鞋带公式取绝对值，适用于任意简单多边形）。 */
    private double polygonArea(JsonNode ring) {
        double sum = 0D;
        int n = ring.size();
        for (int i = 0; i < n; i++) {
            JsonNode p = ring.get(i);
            JsonNode q = ring.get((i + 1) % n);
            sum += p.path(0).asDouble() * q.path(1).asDouble()
                    - q.path(0).asDouble() * p.path(1).asDouble();
        }
        return Math.abs(sum) / 2.0d;
    }

    /** 轮廓外接矩形 [宽, 高]（mm）。 */
    private double[] bboxOf(JsonNode outer) {
        double minX = Double.MAX_VALUE, minY = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE, maxY = -Double.MAX_VALUE;
        for (JsonNode pt : outer) {
            double x = pt.path(0).asDouble();
            double y = pt.path(1).asDouble();
            minX = Math.min(minX, x);
            minY = Math.min(minY, y);
            maxX = Math.max(maxX, x);
            maxY = Math.max(maxY, y);
        }
        if (minX > maxX || minY > maxY) {
            return new double[]{0D, 0D};
        }
        return new double[]{maxX - minX, maxY - minY};
    }

    private double round2(double v) {
        return Math.round(v * 100.0d) / 100.0d;
    }

    private double round4(double v) {
        return Math.round(v * 10000.0d) / 10000.0d;
    }
}
