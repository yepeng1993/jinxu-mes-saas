package com.jinxu.mes.dto;

import com.jinxu.mes.common.exception.ErrorMsg;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 废料登记新增/更新请求 DTO
 */
@Data
public class WasteSaveDTO {

    /** 主键（为空=新增） */
    private Long id;

    /** 废料单号（同租户唯一） */
    @NotBlank(message = ErrorMsg.BASIC_CODE_REQUIRED)
    private String wasteNo;

    /** 关联工单ID（可空） */
    private Long orderId;

    /** 物料ID（可空） */
    private Long materialId;

    /** 余料ID（可空） */
    private Long remnantId;

    /** 废料原因 */
    private String reason;

    /** 数量（必须 > 0） */
    @NotNull(message = ErrorMsg.QTY_MUST_POSITIVE)
    @Positive(message = ErrorMsg.QTY_MUST_POSITIVE)
    private BigDecimal quantity;

    /** 重量（kg） */
    @DecimalMin(value = "0", message = ErrorMsg.WASTE_WEIGHT_NON_NEGATIVE)
    private BigDecimal weightKg;

    /** 备注 */
    private String remark;
}
