package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 废料登记 */
@Data @EqualsAndHashCode(callSuper = true) @TableName("t_waste")
public class WasteDO extends BaseDO {
    private String wasteNo;
    private Long orderId;
    private Long materialId;
    private Long remnantId;
    private String reason;
    private java.math.BigDecimal quantity;
    private java.math.BigDecimal weightKg;
    private String remark;
    private Long createdBy;
}
