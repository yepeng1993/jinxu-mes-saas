package com.jinxu.mes.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 报工记录响应 VO
 */
@Data
public class OrderReportVO {

    private Long id;
    private Long tenantId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Boolean isDeleted;

    private Long orderId;
    private Long taskId;
    private Long reporterId;
    private Long teamId;
    private BigDecimal finishQty;
    private BigDecimal defectQty;
    private BigDecimal reworkQty;
    private LocalDateTime reportTime;
    private BigDecimal durationMin;
    private String remark;
}
