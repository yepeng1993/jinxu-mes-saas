package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 报工记录 */
@Data @EqualsAndHashCode(callSuper = true) @TableName("t_order_report")
public class OrderReportDO extends BaseDO {
    private Long orderId;
    private Long taskId;
    private Long reporterId;
    private Long teamId;
    private java.math.BigDecimal finishQty;
    private java.math.BigDecimal defectQty;
    private java.math.BigDecimal reworkQty;
    private java.time.LocalDateTime reportTime;
    /** 实际耗时（分钟） */
    private java.math.BigDecimal durationMin;
    private String remark;
    /** 客户端请求号（幂等键）：同一请求号重复提交只入账一次 */
    private String requestId;
}
