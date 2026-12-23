package com.jinxu.mes.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 质检单响应 VO（含解析后的工单号 / 检验员名）
 */
@Data
public class QCOrderVO {

    private Long id;
    private Long tenantId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Boolean isDeleted;

    /** 质检单号 */
    private String qcNo;

    /** 工单ID */
    private Long orderId;
    /** 工单号（展示） */
    private String orderNo;

    /** 质检类型 FIRST/PATROL/FINAL */
    private String qcType;

    /** 抽检数量 */
    private BigDecimal sampleQty;
    /** 合格数量 */
    private BigDecimal passQty;
    /** 不良数量 */
    private BigDecimal defectQty;

    /** 检验员ID */
    private Long inspectorId;
    /** 检验员姓名（展示） */
    private String inspectorName;

    /** 质检时间 */
    private LocalDateTime qcTime;

    /** 结果 1合格 2不合格 3让步接收 */
    private Integer result;

    /** 备注 */
    private String remark;
}
