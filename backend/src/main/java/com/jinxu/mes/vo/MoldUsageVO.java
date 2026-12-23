package com.jinxu.mes.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 模具领用/归还响应 VO（含解析后的模具名 / 工单号 / 领用人名）
 */
@Data
public class MoldUsageVO {

    private Long id;
    private Long tenantId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Boolean isDeleted;

    /** 模具ID */
    private Long moldId;
    /** 模具名称（展示） */
    private String moldName;

    /** 关联工单ID */
    private Long orderId;
    /** 工单号（展示） */
    private String orderNo;

    /** 领用人ID */
    private Long userId;
    /** 领用人姓名（展示） */
    private String userName;

    /** 领用时间 */
    private LocalDateTime checkOutAt;
    /** 归还时间（为空=未归还） */
    private LocalDateTime checkInAt;

    /** 冲次增量 */
    private Long strokeAdded;

    /** 备注 */
    private String remark;
}
