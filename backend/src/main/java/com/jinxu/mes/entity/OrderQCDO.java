package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 质检记录（简化） */
@Data @EqualsAndHashCode(callSuper = true) @TableName("t_qc_order")
public class OrderQCDO extends BaseDO {
    private String qcNo;
    private Long orderId;
    private String qcType;
    private java.math.BigDecimal sampleQty;
    private Integer result; // 1=合格 2=不合格 3=让步
}
