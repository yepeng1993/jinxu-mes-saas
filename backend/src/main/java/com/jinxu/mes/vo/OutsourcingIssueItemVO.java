package com.jinxu.mes.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 外协发料明细 VO
 */
@Data
public class OutsourcingIssueItemVO {

    private Long id;

    /** 所属发料单 */
    private Long issueId;

    /** 物料ID */
    private Long materialId;

    /** 数量 */
    private BigDecimal quantity;

    /** 单价（取扣减前移动加权均价） */
    private BigDecimal unitCost;

    /** 金额 */
    private BigDecimal amount;
}
