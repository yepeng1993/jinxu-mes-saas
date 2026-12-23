package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 模具修模 */
@Data @EqualsAndHashCode(callSuper = true) @TableName("t_mold_repair")
public class MoldRepairDO extends BaseDO {
    private Long moldId;
    private java.time.LocalDate repairDate;
    private String repairContent;
    private java.math.BigDecimal repairCost;
    private java.time.LocalDateTime doneAt;
    private String remark;
}
