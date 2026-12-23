package com.jinxu.mes.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 销售订单一键生成工单的结果 VO（每行明细对应一张工单）
 */
@Data
public class ProductionOrderCreatedVO {

    /** 新建工单ID */
    private Long orderId;

    /** 工单号 */
    private String orderNo;

    /** 产品ID */
    private Long productId;

    /** 产品名称 */
    private String productName;

    /** 计划数量 */
    private BigDecimal planQuantity;

    /** 该工单展开的派工任务条数（无工艺路线时为 0） */
    private Integer taskCount;
}
