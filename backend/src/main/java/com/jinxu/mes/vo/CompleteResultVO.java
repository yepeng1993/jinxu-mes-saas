package com.jinxu.mes.vo;

import lombok.Data;

/**
 * 工单完工响应 VO（返回工单 + 重算后的成本）
 * JSON key 保持 order / cost 不变
 */
@Data
public class CompleteResultVO {

    /** 完工后的工单 */
    private ProductionOrderVO order;

    /** 重算后的工单成本 */
    private OrderCostVO cost;
}
