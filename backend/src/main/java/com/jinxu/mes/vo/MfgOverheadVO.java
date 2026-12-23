package com.jinxu.mes.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 制造费用响应 VO
 */
@Data
public class MfgOverheadVO {

    private Long id;
    private Long tenantId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Boolean isDeleted;

    /** 费用期间（如 2026-11） */
    private String period;

    /** 类别 ELECTRICITY/WATER/RENT/OTHER */
    private String category;

    /** 金额 */
    private BigDecimal amount;

    /** 分摊规则 HOUR/QTY/COST/EQUAL */
    private String allocateRule;

    /** 备注 */
    private String remark;
}
