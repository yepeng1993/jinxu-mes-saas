package com.jinxu.mes.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 派工任务响应 VO
 */
@Data
public class OrderTaskVO {

    private Long id;
    private Long tenantId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Boolean isDeleted;

    private Long orderId;
    private Long processId;
    private String processNameSnapshot;
    private Integer routeSeqNo;
    private Long assigneeId;
    private Long teamId;
    private BigDecimal planQuantity;
    private BigDecimal finishedQty;
    private BigDecimal defectQty;
    private LocalDateTime startAt;
    private LocalDateTime endAt;
    private Integer status;
    private String remark;
}
