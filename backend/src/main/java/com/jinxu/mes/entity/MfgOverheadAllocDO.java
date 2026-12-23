package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 制造费用分摊明细 */
@Data @EqualsAndHashCode(callSuper = false) @TableName("t_mfg_overhead_alloc")
public class MfgOverheadAllocDO {
    private Long id;
    private Long tenantId;
    private Long overheadId;
    private Long orderId;
    private java.math.BigDecimal ratio;
    private java.math.BigDecimal amount;
}
