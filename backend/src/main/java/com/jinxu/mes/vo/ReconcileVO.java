package com.jinxu.mes.vo;

import lombok.Data;

import java.math.BigDecimal;

/** 库存对平校验 VO */
@Data
public class ReconcileVO {
    private Long materialId;
    private Long warehouseId;
    private BigDecimal stockQty;
    private BigDecimal flowSum;
    private BigDecimal diff;
    private Boolean balanced;
}
