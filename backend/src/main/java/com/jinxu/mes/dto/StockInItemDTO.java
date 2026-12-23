package com.jinxu.mes.dto;

import com.jinxu.mes.common.exception.ErrorMsg;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.math.BigDecimal;

/** 入库明细请求 DTO */
@Data
public class StockInItemDTO {
    /** 物料ID */
    private Long materialId;
    /** 张数（板材） */
    @DecimalMin(value = "0", message = ErrorMsg.QTY_NON_NEGATIVE)
    private BigDecimal quantitySheet;
    /** 吨（板材） */
    @DecimalMin(value = "0", message = ErrorMsg.QTY_NON_NEGATIVE)
    private BigDecimal quantityTon;
    /** 数量（基本单位） */
    @Positive(message = ErrorMsg.QTY_MUST_POSITIVE)
    private BigDecimal quantity;
    /** 单位成本 */
    @DecimalMin(value = "0", message = ErrorMsg.UNIT_COST_NON_NEGATIVE)
    private BigDecimal unitCost;
    /** 批次号 */
    private String batchNo;
    /** 库位 */
    private Long locationId;
}
