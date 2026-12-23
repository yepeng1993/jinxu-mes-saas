package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 质检单 */
@Data @EqualsAndHashCode(callSuper = true) @TableName("t_qc_order")
public class QCOrderDO extends BaseDO {
    private String qcNo;
    private Long orderId;
    private String qcType;
    private java.math.BigDecimal sampleQty;
    private java.math.BigDecimal passQty;
    private java.math.BigDecimal defectQty;
    private Long inspectorId;
    private java.time.LocalDateTime qcTime;
    private Integer result;
    private String remark;
}
