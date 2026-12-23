package com.jinxu.mes.dto;

import com.jinxu.mes.common.exception.ErrorMsg;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 制造费用新增/更新请求 DTO
 */
@Data
public class MfgOverheadSaveDTO {

    /** 主键（为空=新增） */
    private Long id;

    /** 费用期间（如 2026-11） */
    @NotBlank
    private String period;

    /** 类别 ELECTRICITY/WATER/RENT/OTHER */
    @NotBlank
    private String category;

    /** 金额（>=0） */
    @NotNull(message = ErrorMsg.QTY_MUST_POSITIVE)
    @PositiveOrZero(message = ErrorMsg.QTY_MUST_POSITIVE)
    private BigDecimal amount;

    /** 分摊规则 HOUR/QTY/COST/EQUAL */
    @NotBlank
    private String allocateRule;

    /** 备注 */
    private String remark;
}
