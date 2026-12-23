package com.jinxu.mes.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 工单成本响应 VO（毛利核算结果）
 */
@Data
public class OrderCostVO {
    private Long id;
    private Long tenantId;
    private Long orderId;
    private String orderNo;
    private String productName;
    private BigDecimal materialCost;
    private BigDecimal outsourceCost;
    private BigDecimal laborCost;
    private BigDecimal mfgOverhead;
    private BigDecimal totalCost;
    private BigDecimal revenue;
    private BigDecimal grossProfit;
    private BigDecimal grossProfitRate;
    private LocalDateTime calcTime;
}
