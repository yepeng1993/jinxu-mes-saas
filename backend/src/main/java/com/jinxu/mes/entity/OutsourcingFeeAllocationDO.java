package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 外协费用分摊记录
 * ★ 差异化：一张费用单按工单数量/重量自动分摊到各工单成本
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("t_outsourcing_fee_allocation")
public class OutsourcingFeeAllocationDO {

    /** 注意：此表无租户自动填充，需要显式赋值 tenantId */
    private Long id;
    private Long tenantId;
    private Long feeId;
    private Long orderId;

    /** 分摊比例 */
    private BigDecimal ratio;

    /** 分摊金额 */
    private BigDecimal amount;

    private LocalDateTime createdAt;
}
