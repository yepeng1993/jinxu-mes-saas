package com.jinxu.mes.vo;

import lombok.Data;

import java.math.BigDecimal;

/** 计件工资单 VO（含员工/工单/工序名称） */
@Data
public class WageRecordVO {

    private Long id;
    private Long tenantId;

    /** 工资期间 yyyy-MM */
    private String period;

    /** 员工用户ID */
    private Long userId;
    /** 员工姓名（回填） */
    private String userName;

    /** 关联工单ID */
    private Long orderId;
    /** 关联工单号（回填） */
    private String orderNo;

    /** 关联工序ID */
    private Long processId;
    /** 关联工序名称（回填） */
    private String processName;

    /** 完成数量 */
    private BigDecimal finishQty;
    /** 计件单价 */
    private BigDecimal unitPrice;
    /** 计件金额 */
    private BigDecimal amount;

    /** 备注 */
    private String remark;
}
