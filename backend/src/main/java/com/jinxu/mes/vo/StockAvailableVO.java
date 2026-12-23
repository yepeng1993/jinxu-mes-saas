package com.jinxu.mes.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 单物料可用量 VO（字段与原 Map key 一一对应）
 * 查不到物料时返回零值对象（materialId/warehouseId + 数量类 0 值，其余为 null）
 */
@Data
public class StockAvailableVO {
    private Long materialId;
    private Long warehouseId;
    private BigDecimal quantity;
    private BigDecimal quantityTon;
    private BigDecimal quantitySheet;
    private BigDecimal amount;
    private String materialCode;
    private String materialName;
    private String unit;
    private Boolean isPlate;
    private BigDecimal sheetWeight;
    private BigDecimal tonToSheet;
}
