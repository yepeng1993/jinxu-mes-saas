package com.jinxu.mes.dto;

import com.jinxu.mes.common.exception.ErrorMsg;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 新增外协费用请求（提供 orderIds 则立即分摊）
 */
@Data
public class OutsourcingFeeCreateDTO {

    /** 供应商（必填） */
    @NotNull(message = ErrorMsg.SUPPLIER_AND_AMOUNT_REQUIRED)
    private Long supplierId;

    /** 工序 */
    private Long processId;

    /** 费用日期 */
    private LocalDate feeDate;

    /** 总加工费（必填） */
    @NotNull(message = ErrorMsg.SUPPLIER_AND_AMOUNT_REQUIRED)
    @DecimalMin(value = "0", message = ErrorMsg.FEE_AMOUNT_NON_NEGATIVE)
    private BigDecimal totalAmount;

    /** 分摊方式：BY_ORDER / BY_WEIGHT / BY_QTY / BY_RETURN_QTY */
    private String settleMethod;

    /** 参与分摊的工单列表 */
    private List<Long> orderIds;

    /** 备注 */
    private String remark;
}
