package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 工单（核心实体）
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_production_order")
public class ProductionOrderDO extends BaseDO {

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
}
