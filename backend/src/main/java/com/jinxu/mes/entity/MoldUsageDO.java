package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 模具领用 */
@Data @EqualsAndHashCode(callSuper = true) @TableName("t_mold_usage")
public class MoldUsageDO extends BaseDO {
    private Long moldId;
    private Long orderId;
    private Long userId;
    private java.time.LocalDateTime checkOutAt;
    private java.time.LocalDateTime checkInAt;
    private Long strokeAdded;
    private String remark;
}
