package com.jinxu.mes.vo;

import lombok.Data;

import java.math.BigDecimal;

/** 生产报表 VO（按工单聚合） */
@Data
public class ProductionReportVO {

    /** 工单编号 */
    private String orderNo;

    /** 产品名称（快照） */
    private String productName;

    /** 计划数量 */
    private BigDecimal planQuantity;

    /** 已完工数量 */
    private BigDecimal finishedQty;

    /** 不良数量 */
    private BigDecimal defectQty;

    /** 完工率 = 已完工数量 / 计划数量（保留 4 位小数；计划为 0 时返回 0） */
    private BigDecimal finishRate;
}
