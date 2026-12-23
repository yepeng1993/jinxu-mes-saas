package com.jinxu.mes.dto;

import com.jinxu.mes.common.exception.ErrorMsg;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.math.BigDecimal;

/** 领料出库明细请求 DTO */
@Data
public class StockOutItemDTO {
    /** 物料ID */
    private Long materialId;
    /** 余料ID（领料直接选余料出库时传入） */
    private Long remnantId;
    /** 数量 */
    @Positive(message = ErrorMsg.QTY_MUST_POSITIVE)
    private BigDecimal quantity;
    /** 批次号 */
    private String batchNo;
    /** 单位成本 */
    @DecimalMin(value = "0", message = ErrorMsg.UNIT_COST_NON_NEGATIVE)
    private BigDecimal unitCost;
    /** 库位 */
    private Long locationId;
}
