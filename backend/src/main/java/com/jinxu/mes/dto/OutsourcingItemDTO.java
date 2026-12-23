package com.jinxu.mes.dto;

import com.jinxu.mes.common.exception.ErrorMsg;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 外协单据明细请求项（发料 / 回料通用）
 */
@Data
public class OutsourcingItemDTO {

    /** 物料ID */
    private Long materialId;

    /** 数量 */
    @Positive(message = ErrorMsg.QTY_MUST_POSITIVE)
    private BigDecimal quantity;
}
