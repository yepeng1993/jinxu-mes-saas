package com.jinxu.mes.dto;

import com.jinxu.mes.common.exception.ErrorMsg;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 派工任务新增/更新请求 DTO
 */
@Data
public class OrderTaskSaveDTO {

    /** 主键（为空=新增） */
    private Long id;

    /** 工单ID */
    @NotNull(message = ErrorMsg.ORDER_ID_REQUIRED)
    private Long orderId;

    /** 工序ID */
    @NotNull
    private Long processId;

    /** 工序名称快照 */
    private String processNameSnapshot;

    /** 路线序号 */
    private Integer routeSeqNo;

    /** 负责人ID */
    private Long assigneeId;

    /** 班组ID */
    private Long teamId;

    /** 计划数量 */
    @NotNull(message = ErrorMsg.PLAN_QTY_REQUIRED)
    @Positive(message = ErrorMsg.PLAN_QTY_POSITIVE)
    private BigDecimal planQuantity;

    /** 备注 */
    private String remark;
}
