package com.jinxu.mes.dto;

import com.jinxu.mes.common.exception.ErrorMsg;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.math.BigDecimal;

/**
 * BOM 新增/更新请求 DTO
 */
@Data
public class BomSaveDTO {

    /** 主键（为空=新增） */
    private Long id;

    /** 所属产品ID */
    @NotNull
    private Long productId;

    /** 父BOM行ID（可空） */
    private Long parentBomId;

    /** 物料ID */
    @NotNull
    private Long materialId;

    /** 用量（必须 > 0） */
    @NotNull(message = ErrorMsg.QTY_MUST_POSITIVE)
    @Positive(message = ErrorMsg.QTY_MUST_POSITIVE)
    private BigDecimal quantity;

    /** 损耗率 */
    @DecimalMin(value = "0", message = ErrorMsg.SCRAP_RATE_RANGE)
    @DecimalMax(value = "1", message = ErrorMsg.SCRAP_RATE_RANGE)
    private BigDecimal scrapRate;

    /** 备注 */
    private String remark;
}
