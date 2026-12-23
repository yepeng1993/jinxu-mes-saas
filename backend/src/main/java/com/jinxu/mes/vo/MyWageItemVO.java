package com.jinxu.mes.vo;

import lombok.Data;

import java.math.BigDecimal;

/** 我的计件工资明细项 VO（H5 工人端按月查看本人计件工资） */
@Data
public class MyWageItemVO {

    /** 计件工资记录ID */
    private Long id;

    /** 关联工单ID（可空） */
    private Long orderId;
    /** 关联工单号（回填） */
    private String orderNo;

    /** 关联工序ID（可空） */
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
