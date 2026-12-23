package com.jinxu.mes.dto;

import com.jinxu.mes.common.exception.ErrorMsg;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 送货单明细请求 DTO
 */
@Data
public class DeliveryNoteItemDTO {

    /** 物料ID */
    private Long materialId;

    /** 数量 */
    @Positive(message = ErrorMsg.QTY_MUST_POSITIVE)
    private BigDecimal quantity;

    /** 备注 */
    private String remark;
}
