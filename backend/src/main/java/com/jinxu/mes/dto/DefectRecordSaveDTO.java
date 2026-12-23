package com.jinxu.mes.dto;

import com.jinxu.mes.common.exception.ErrorMsg;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 不良记录新增/更新请求 DTO
 */
@Data
public class DefectRecordSaveDTO {

    /** 主键（为空=新增） */
    private Long id;

    /** 关联质检单ID（可空） */
    private Long qcOrderId;

    /** 关联工单ID（可空） */
    private Long orderId;

    /** 不良原因ID（可空） */
    private Long defectReasonId;

    /** 不良描述 */
    private String defectDesc;

    /** 不良数量（>=0） */
    @NotNull(message = ErrorMsg.QTY_MUST_POSITIVE)
    @PositiveOrZero(message = ErrorMsg.QTY_MUST_POSITIVE)
    private BigDecimal defectQty;

    /** 图片地址（JSON 数组） */
    private String imageUrls;

    /** 上报人ID（可空） */
    private Long reporterId;

    /** 上报时间 */
    private LocalDateTime reportTime;

    /** 批次号 */
    private String batchNo;

    /** 序列号 */
    private String snCode;
}
