package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 工序字典 */
@Data @EqualsAndHashCode(callSuper = true) @TableName("t_process")
public class ProcessDO extends BaseDO {
    private String processCode;
    private String processName;
    private java.math.BigDecimal unitPrice;
    private java.math.BigDecimal standardTime;
    private Boolean isOutsource;
    private String remark;
}
