package com.jinxu.mes.dto;

import com.jinxu.mes.common.exception.ErrorMsg;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 工单新增/更新请求 DTO
 * 字段名与前端原请求体 key 一致
 */
@Data
public class ProductionOrderSaveDTO {

    /** 主键（为空=新增） */
    private Long id;

    /** 工单编号（为空自动生成） */
    private String orderNo;

    /** 产品ID */
    private Long productId;

    /** 计划数量 */
    @Positive(message = ErrorMsg.PLAN_QTY_POSITIVE)
    private BigDecimal planQuantity;

    /** 计划开始日期 */
    private LocalDate planStartDate;

    /** 计划结束日期 */
    private LocalDate planEndDate;

    /** 优先级 1最高 5最低 */
    private Integer priority;

    /** 销售订单关联 */
    private Long salesOrderId;

    /** 备注 */
    private String remark;
}
