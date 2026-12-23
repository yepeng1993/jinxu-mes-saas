package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 外协费用（加工费）
 * ★ 差异化：支持按工单自动分摊
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_outsourcing_fee")
public class OutsourcingFeeDO extends BaseDO {

    /** 费用单号 */
    private String feeNo;

    /** 供应商 */
    private Long supplierId;

    /** 工序 */
    private Long processId;

    /** 费用日期 */
    private LocalDate feeDate;

    /** 总加工费 */
    private BigDecimal totalAmount;

    /** 分摊方式：BY_ORDER / BY_WEIGHT / BY_QTY */
    private String settleMethod;

    /** 是否已分摊 */
    private Boolean isAllocated;

    private String remark;
}
