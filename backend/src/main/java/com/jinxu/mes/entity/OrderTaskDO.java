package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 派工任务 */
@Data @EqualsAndHashCode(callSuper = true) @TableName("t_order_task")
public class OrderTaskDO extends BaseDO {
    private Long orderId;
    private Long processId;
    private String processNameSnapshot;
    private Integer routeSeqNo;
    private Long assigneeId;
    private Long teamId;
    private java.math.BigDecimal planQuantity;
    private java.math.BigDecimal finishedQty;
    private java.math.BigDecimal defectQty;
    private java.time.LocalDateTime startAt;
    private java.time.LocalDateTime endAt;
    private Integer status;
    private String remark;
    /** 强制开工原因（越过前道工序联锁时填写，正常开工为空） */
    private String forceStartReason;
    /** 强制开工操作人ID（越过前道工序联锁时的操作人） */
    private Long forceStartBy;
}
