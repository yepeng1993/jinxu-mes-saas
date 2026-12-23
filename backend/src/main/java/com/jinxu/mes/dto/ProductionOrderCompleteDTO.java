package com.jinxu.mes.dto;

import com.jinxu.mes.common.exception.ErrorMsg;
import jakarta.validation.constraints.DecimalMin;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 工单完工请求 DTO
 * 字段名与前端原请求体 key 一致
 */
@Data
public class ProductionOrderCompleteDTO {

    /** 完工数量 */
    @DecimalMin(value = "0", message = ErrorMsg.FINISHED_QTY_NON_NEGATIVE)
    private BigDecimal finishedQty;

    /** 不良数量 */
    @DecimalMin(value = "0", message = ErrorMsg.DEFECT_QTY_NON_NEGATIVE)
    private BigDecimal defectQty;
}
