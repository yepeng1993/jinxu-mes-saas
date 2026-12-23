package com.jinxu.mes.dto;

import com.jinxu.mes.common.exception.ErrorMsg;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 采购订单明细请求 DTO
 * <p>amount 由后端按 quantity × unitPrice 计算回填；板材可录入吨/张。</p>
 */
@Data
public class PurchaseOrderItemDTO {

    /** 物料ID */
    private Long materialId;

    /** 数量 */
    @Positive(message = ErrorMsg.QTY_MUST_POSITIVE)
    private BigDecimal quantity;

    /** 单价 */
    @Positive(message = ErrorMsg.UNIT_PRICE_POSITIVE)
    private BigDecimal unitPrice;

    /** 吨（板材） */
    @Positive(message = ErrorMsg.QTY_MUST_POSITIVE)
    private BigDecimal quantityTon;

    /** 张数（板材） */
    @Positive(message = ErrorMsg.QTY_MUST_POSITIVE)
    private BigDecimal quantitySheet;

    /** 备注 */
    private String remark;
}
