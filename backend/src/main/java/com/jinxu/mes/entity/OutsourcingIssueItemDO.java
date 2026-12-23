package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 外协发料明细 */
@Data @EqualsAndHashCode(callSuper = false) @TableName("t_outsourcing_issue_item")
public class OutsourcingIssueItemDO {
    private Long id;
    private Long issueId;
    private Long materialId;
    private java.math.BigDecimal quantity;
    private java.math.BigDecimal unitCost;
    private java.math.BigDecimal amount;
}
