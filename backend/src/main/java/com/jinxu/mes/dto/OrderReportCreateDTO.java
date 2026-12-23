package com.jinxu.mes.dto;

import com.jinxu.mes.common.exception.ErrorMsg;
import jakarta.validation.constraints.DecimalMin;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 报工新增请求 DTO
 * 字段名与前端原请求体 key 一致
 */
@Data
public class OrderReportCreateDTO {

    /** 工单ID */
    private Long orderId;

    /** 派工任务ID */
    private Long taskId;

    /** 合格数量 */
    @DecimalMin(value = "0", message = ErrorMsg.QUALIFIED_QTY_INVALID)
    private BigDecimal finishQty;

    /** 不良数量 */
    @DecimalMin(value = "0", message = ErrorMsg.DEFECT_QTY_NON_NEGATIVE)
    private BigDecimal defectQty;

    /** 返工数量 */
    @DecimalMin(value = "0", message = ErrorMsg.DEFECT_QTY_NON_NEGATIVE)
    private BigDecimal reworkQty;

    /** 实际耗时（分钟） */
    private BigDecimal durationMin;

    /** 不良原因ID（不良数量 > 0 时必填，用于联动生成不良记录） */
    private Long defectReasonId;

    /** 不良描述 */
    private String defectDesc;

    /** 备注 */
    private String remark;

    /**
     * 客户端请求号（幂等键）
     * <p>网络重试 / 离线补传时保持不变，服务端据此保证同一操作只入账一次。</p>
     */
    private String requestId;
}
