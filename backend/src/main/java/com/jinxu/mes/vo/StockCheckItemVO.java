package com.jinxu.mes.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 库存盘点明细响应 VO
 */
@Data
public class StockCheckItemVO {

    private Long id;
    private Long checkId;
    private Long materialId;
    private BigDecimal systemQty;
    private BigDecimal actualQty;
    private BigDecimal diffQty;
}
