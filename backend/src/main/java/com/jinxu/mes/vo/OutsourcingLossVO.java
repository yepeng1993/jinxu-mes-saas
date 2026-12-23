package com.jinxu.mes.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 外协损耗查询 VO（发料数量 − 已回料数量）
 */
@Data
public class OutsourcingLossVO {

    /** 工单ID */
    private Long orderId;

    /** 该工单发料数量合计 */
    private BigDecimal issueQty;

    /** 该工单已回料数量合计 */
    private BigDecimal returnQty;

    /** 损耗 = 发料数量 − 回料数量 */
    private BigDecimal lossQty;
}
