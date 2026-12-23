package com.jinxu.mes.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 库存流水分页行 VO（字段与原 Map key 一一对应） */
@Data
public class StockFlowVO {
    private Long id;
    private LocalDateTime createdAt;
    private Long warehouseId;
    private Long locationId;
    private Long materialId;
    private String batchNo;
    private String bizType;
    private Long bizId;
    private String bizNo;
    private BigDecimal quantity;
    private BigDecimal quantityTon;
    private BigDecimal quantitySheet;
    private BigDecimal beforeQty;
    private BigDecimal afterQty;
    private BigDecimal unitCost;
    private Long operatorId;
    private String remark;
}
