package com.jinxu.mes.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 外协费用分摊记录 VO
 */
@Data
public class OutsourcingFeeAllocationVO {

    private Long id;
    private Long tenantId;
    private Long feeId;
    private Long orderId;

    /** 分摊比例 */
    private BigDecimal ratio;

    /** 分摊金额 */
    private BigDecimal amount;

    private LocalDateTime createdAt;

    /** 费用单号（展示字段） */
    private String feeNo;

    /** 工单号（展示字段） */
    private String orderNo;
}
