package com.jinxu.mes.dto;

import com.jinxu.mes.common.exception.ErrorMsg;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 采购入库明细请求 DTO
 */
@Data
public class PurchaseReceiptItemDTO {

    /** 物料ID */
    private Long materialId;

    /** 数量 */
    @Positive(message = ErrorMsg.QTY_MUST_POSITIVE)
    private BigDecimal quantity;

    /** 吨（板材） */
    @Positive(message = ErrorMsg.QTY_MUST_POSITIVE)
    private BigDecimal quantityTon;

    /** 张数（板材） */
    @Positive(message = ErrorMsg.QTY_MUST_POSITIVE)
    private BigDecimal quantitySheet;

    /** 批次号 */
    @Pattern(regexp = "^$|^[^\\s\\u4e00-\\u9fa5]+$", message = ErrorMsg.BATCH_NO_INVALID)
    private String batchNo;

    /** 备注 */
    private String remark;
}
