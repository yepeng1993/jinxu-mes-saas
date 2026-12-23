package com.jinxu.mes.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 工单响应 VO（工单表字段 + 产品名 / 创建人名）
 */
@Data
public class ProductionOrderVO {

    private Long id;
    private Long tenantId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Boolean isDeleted;

    /** 工单编号 */
    private String orderNo;

    /** 产品ID */
    private Long productId;

    /** 产品名称快照 */
    private String productNameSnapshot;

    /** 计划数量 */
    private BigDecimal planQuantity;

    /** 已完工数量 */
    private BigDecimal finishedQty;

    /** 不良数量 */
    private BigDecimal defectQty;

    /** 返工数量 */
    private BigDecimal reworkQty;

    /** 计划开始/结束 */
    private LocalDate planStartDate;
    private LocalDate planEndDate;

    /** 实际开始/结束 */
    private LocalDateTime actualStartAt;
    private LocalDateTime actualEndAt;

    /** 销售订单关联 */
    private Long salesOrderId;

    /** 优先级 1最高 5最低 */
    private Integer priority;

    /** 状态：见 OrderStatus */
    private Integer status;

    /** 备注 */
    private String remark;

    /** 创建人 */
    private Long createdBy;

    /** 产品名称（展示） */
    private String productName;

    /** 创建人名称（展示） */
    private String createdByName;
}
