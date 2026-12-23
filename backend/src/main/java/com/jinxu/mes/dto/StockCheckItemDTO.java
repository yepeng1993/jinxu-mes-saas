package com.jinxu.mes.dto;

import com.jinxu.mes.common.exception.ErrorMsg;
import jakarta.validation.constraints.DecimalMin;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 库存盘点明细行请求 DTO
 */
@Data
public class StockCheckItemDTO {

    /** 物料ID */
    private Long materialId;

    /** 系统数量 */
    @DecimalMin(value = "0", message = ErrorMsg.QTY_NON_NEGATIVE)
    private BigDecimal systemQty;

    /** 实盘数量 */
    @DecimalMin(value = "0", message = ErrorMsg.QTY_NON_NEGATIVE)
    private BigDecimal actualQty;
}
