package com.jinxu.mes.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 不良记录响应 VO（含解析后的质检单号 / 工单号 / 上报人名）
 */
@Data
public class DefectRecordVO {

    private Long id;
    private Long tenantId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Boolean isDeleted;

    /** 关联质检单ID */
    private Long qcOrderId;
    /** 质检单号（展示） */
    private String qcNo;

    /** 关联工单ID */
    private Long orderId;
    /** 工单号（展示） */
    private String orderNo;

    /** 不良原因ID */
    private Long defectReasonId;

    /** 不良描述 */
    private String defectDesc;

    /** 不良数量 */
    private BigDecimal defectQty;

    /** 图片地址（JSON 数组） */
    private String imageUrls;

    /** 上报人ID */
    private Long reporterId;
    /** 上报人姓名（展示） */
    private String reporterName;

    /** 上报时间 */
    private LocalDateTime reportTime;

    /** 批次号 */
    private String batchNo;

    /** 序列号 */
    private String snCode;
}
