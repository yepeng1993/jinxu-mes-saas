package com.jinxu.mes.dto;

import com.jinxu.mes.common.exception.ErrorMsg;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 销售订单明细请求 DTO
 * <p>amount 由后端按 quantity × unitPrice 计算回填，前端可不传。</p>
 */
@Data
public class SalesOrderItemDTO {

    /** 物料ID */
    private Long materialId;

    /** 规格（物料规格快照） */
    private String materialSpec;

    /** 数量 */
    @Positive(message = ErrorMsg.QTY_MUST_POSITIVE)
    private BigDecimal quantity;

    /** 单价 */
    @Positive(message = ErrorMsg.UNIT_PRICE_POSITIVE)
    private BigDecimal unitPrice;

    /** 备注 */
    private String remark;
}
