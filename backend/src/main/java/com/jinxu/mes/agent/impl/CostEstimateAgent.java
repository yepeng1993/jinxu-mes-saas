package com.jinxu.mes.agent.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.jinxu.mes.agent.core.support.AgentPayloads;
import com.jinxu.mes.agent.spi.AgentCapabilities;
import com.jinxu.mes.agent.spi.AgentComponent;
import com.jinxu.mes.agent.spi.AgentContext;
import com.jinxu.mes.agent.spi.AgentRequest;
import com.jinxu.mes.agent.spi.AgentResponse;

/**
 * 成本测算能力（cost.estimate）。
 *
 * <p>产物 C：基于用料预算（B）的材料成本，叠加人工、设备、能耗与损耗，
 * 测算单件与整批成本。</p>
 *
 * <p>本地 Java 实现，确定性计算。云函数接入后可平滑切换。</p>
 */
@AgentComponent("成本测算")
public class CostEstimateAgent extends AbstractLocalAgent<AgentRequest, AgentResponse> {

    @Override
    protected String capabilityCode() {
        return AgentCapabilities.COST_ESTIMATE;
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

        // 材料成本（元）：优先取上游用料预算透传，否则按用料重量 × 单价估算
        double materialWeight = AgentPayloads.num(payload, "totalWeightKg");
        double materialPrice = AgentPayloads.num(payload, "materialPricePerKg");
        double materialCost = AgentPayloads.num(payload, "materialCost");
        if (materialCost <= 0) {
            materialCost = materialWeight * materialPrice;
        }

        // 人工成本（元）：工时 × 工时单价
        double laborHours = AgentPayloads.num(payload, "laborHours");
        double laborRate = AgentPayloads.num(payload, "laborRatePerHour");
        double laborCost = laborHours * laborRate;

        // 设备成本（元）：机时 × 机时单价
        double machineHours = AgentPayloads.num(payload, "machineHours");
        double machineRate = AgentPayloads.num(payload, "machineRatePerHour");
        double machineCost = machineHours * machineRate;

        // 能耗与辅料（元），按重量比例估算，缺省 15%
        double energyRatio = AgentPayloads.num(payload, "energyRatio");
        energyRatio = energyRatio > 0 ? energyRatio : 0.15;
        double energyCost = materialCost * energyRatio;

        double qty = AgentPayloads.num(payload, "qty");
        qty = qty > 0 ? qty : 1;

        double totalCost = materialCost + laborCost + machineCost + energyCost;
        double unitCost = totalCost / qty;

        ObjectNode result = AgentPayloads.object();
        result.put("materialCost", round2(materialCost));
        result.put("laborCost", round2(laborCost));
        result.put("machineCost", round2(machineCost));
        result.put("energyCost", round2(energyCost));
        result.put("totalCost", round2(totalCost));
        result.put("qty", qty);
        result.put("unitCost", round4(unitCost));

        return AgentResponse.success(result);
    }

    private double round2(double v) {
        return Math.round(v * 100.0d) / 100.0d;
    }

    private double round4(double v) {
        return Math.round(v * 10000.0d) / 10000.0d;
    }
}
