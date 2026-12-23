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
 * 报价生成能力（quotation.generate）。
 *
 * <p>产物 C+：基于成本测算（C）的单件成本，叠加利润率、税费与数量折扣，
 * 生成正式报价单。</p>
 */
@AgentComponent("报价生成")
public class QuotationAgent extends AbstractLocalAgent<AgentRequest, AgentResponse> {

    @Override
    protected String capabilityCode() {
        return AgentCapabilities.QUOTATION_GENERATE;
    }

    @Override
    protected String versionCode() {
        return "1.0";
    }

    @Override
    protected java.util.Set<String> dependsOn() {
        return java.util.Set.of(AgentCapabilities.COST_ESTIMATE);
    }

    @Override
    public AgentResponse execute(AgentRequest input, AgentContext ctx) {
        JsonNode payload = input.getPayload();

        double unitCost = AgentPayloads.num(payload, "unitCost");
        double qty = AgentPayloads.num(payload, "qty");
        qty = qty > 0 ? qty : 1;
        // 利润率（%），缺省 25%
        double marginRate = AgentPayloads.num(payload, "marginRate");
        marginRate = marginRate > 0 ? marginRate : 25.0d;
        // 税率（%），缺省 13%
        double taxRate = AgentPayloads.num(payload, "taxRate");
        taxRate = taxRate > 0 ? taxRate : 13.0d;
        // 数量折扣（%），缺省 0
        double discountRate = AgentPayloads.num(payload, "discountRate");

        // 含税前单价 = 成本 × (1 + 利润率)
        double unitPriceBeforeTax = unitCost * (1 + marginRate / 100.0d);
        // 折扣后单价
        double unitPrice = unitPriceBeforeTax * (1 - discountRate / 100.0d);
        // 含税单价与总价
        double unitPriceWithTax = unitPrice * (1 + taxRate / 100.0d);
        double totalWithTax = unitPriceWithTax * qty;

        ObjectNode result = AgentPayloads.object();
        result.put("unitCost", round4(unitCost));
        result.put("unitPrice", round4(unitPrice));
        result.put("unitPriceWithTax", round4(unitPriceWithTax));
        result.put("qty", qty);
        result.put("marginRate", marginRate);
        result.put("taxRate", taxRate);
        result.put("discountRate", discountRate);
        result.put("totalPriceWithTax", round2(totalWithTax));
        result.put("quoteNo", "Q-" + System.currentTimeMillis());

        return AgentResponse.success(result);
    }

    private double round2(double v) {
        return Math.round(v * 100.0d) / 100.0d;
    }

    private double round4(double v) {
        return Math.round(v * 10000.0d) / 10000.0d;
    }
}
