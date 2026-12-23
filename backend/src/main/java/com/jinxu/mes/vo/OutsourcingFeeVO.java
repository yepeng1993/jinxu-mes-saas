package com.jinxu.mes.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 外协费用 VO
 */
@Data
public class OutsourcingFeeVO {

    private Long id;
    private Long tenantId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Boolean isDeleted;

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

    /** 分摊方式：BY_ORDER / BY_WEIGHT / BY_QTY / BY_RETURN_QTY */
    private String settleMethod;

    /** 是否已分摊 */
    private Boolean isAllocated;

    private String remark;

    /** 供应商名称（展示字段） */
    private String supplierName;

    /** 工序名称（展示字段） */
    private String processName;
}
