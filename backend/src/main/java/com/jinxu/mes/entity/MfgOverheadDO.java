package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 制造费用 */
@Data @EqualsAndHashCode(callSuper = true) @TableName("t_mfg_overhead")
public class MfgOverheadDO extends BaseDO {
    private String period;
    private String category;
    private java.math.BigDecimal amount;
    private String allocateRule;
    private String remark;
}
