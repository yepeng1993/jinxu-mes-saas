package com.jinxu.mes.dto;

import com.jinxu.mes.common.exception.ErrorMsg;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 计件工资单新增/更新请求 DTO
 * 字段名与前端原请求体 key 一致
 */
@Data
public class WageRecordSaveDTO {

    /** 主键（为空=新增） */
    private Long id;

    /** 工资期间 yyyy-MM */
    @NotBlank(message = ErrorMsg.BASIC_CODE_REQUIRED)
    private String period;

    /** 员工用户ID */
    @NotNull(message = ErrorMsg.USERNAME_REQUIRED)
    private Long userId;

    /** 关联工单ID（可空） */
    private Long orderId;

    /** 关联工序ID（可空） */
    private Long processId;

    /** 完成数量（不小于 0） */
    @NotNull(message = ErrorMsg.PLAN_QTY_REQUIRED)
    @DecimalMin(value = "0", message = ErrorMsg.BASIC_WAGE_QTY_INVALID)
    private BigDecimal finishQty;

    /** 计件单价（不小于 0） */
    @NotNull(message = ErrorMsg.SUPPLIER_AND_AMOUNT_REQUIRED)
    @DecimalMin(value = "0", message = ErrorMsg.BASIC_WAGE_PRICE_INVALID)
    private BigDecimal unitPrice;

    /** 备注 */
    private String remark;
}
