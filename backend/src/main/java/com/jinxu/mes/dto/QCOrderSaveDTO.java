package com.jinxu.mes.dto;

import com.jinxu.mes.common.exception.ErrorMsg;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 质检单新增/更新请求 DTO
 */
@Data
public class QCOrderSaveDTO {

    /** 主键（为空=新增） */
    private Long id;

    /** 质检单号 */
    @NotBlank(message = ErrorMsg.BASIC_CODE_REQUIRED)
    private String qcNo;

    /** 工单ID */
    @NotNull(message = ErrorMsg.ORDER_ID_REQUIRED)
    private Long orderId;

    /** 质检类型 FIRST/PATROL/FINAL */
    @NotBlank
    private String qcType;

    /** 抽检数量（>0） */
    @NotNull(message = ErrorMsg.QTY_MUST_POSITIVE)
    @Positive(message = ErrorMsg.QTY_MUST_POSITIVE)
    private BigDecimal sampleQty;

    /** 合格数量（可选；填定时不小于 0） */
    @DecimalMin(value = "0", message = ErrorMsg.BASIC_QC_QTY_INVALID)
    private BigDecimal passQty;

    /** 不良数量（可选；填定时不小于 0） */
    @DecimalMin(value = "0", message = ErrorMsg.BASIC_QC_QTY_INVALID)
    private BigDecimal defectQty;

    /** 检验员ID（可空） */
    private Long inspectorId;

    /** 质检时间 */
    private LocalDateTime qcTime;

    /** 结果 1合格 2不合格 3让步接收 */
    private Integer result;

    /** 备注 */
    private String remark;
}
