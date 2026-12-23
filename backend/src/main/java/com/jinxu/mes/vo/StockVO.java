package com.jinxu.mes.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 实时库存分页行 VO（字段与原 Map key 一一对应） */
@Data
public class StockVO {
    private Long id;
    private Long warehouseId;
    private Long locationId;
    private Long materialId;
    private String batchNo;
    private BigDecimal quantity;
    private BigDecimal quantityTon;
    private BigDecimal quantitySheet;
    private BigDecimal avgUnitCost;
    private LocalDateTime lastUpdateAt;
    private String materialCode;
    private String materialName;
    private String spec;
    private String unit;
    private Boolean isPlate;
    private BigDecimal sheetWeight;
    private BigDecimal tonToSheet;
    private String warehouseName;
}
