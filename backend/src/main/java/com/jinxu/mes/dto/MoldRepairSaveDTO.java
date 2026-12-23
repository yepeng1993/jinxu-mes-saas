package com.jinxu.mes.dto;

import com.jinxu.mes.common.exception.ErrorMsg;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 修模记录新增/更新请求 DTO
 */
@Data
public class MoldRepairSaveDTO {

    /** 主键（为空=新增） */
    private Long id;

    /** 模具ID */
    @NotNull
    private Long moldId;

    /** 维修日期 */
    @NotNull
    private LocalDate repairDate;

    /** 维修内容 */
    @NotBlank
    private String repairContent;

    /** 维修费用（可选；填定时不小于 0） */
    @DecimalMin(value = "0", message = ErrorMsg.BASIC_REPAIR_COST_INVALID)
    private BigDecimal repairCost;

    /** 完成时间（可空=未完成） */
    private LocalDateTime doneAt;

    /** 备注 */
    private String remark;
}
