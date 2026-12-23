package com.jinxu.mes.dto;

import com.jinxu.mes.common.exception.ErrorMsg;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

/**
 * 采购订单新增/更新请求 DTO（单据头 + 明细行）
 */
@Data
public class PurchaseOrderSaveDTO {

    /** 主键（为空=新增） */
    private Long id;

    /** 订单编号（前端生成默认值，后端校验同租户唯一） */
    @NotBlank(message = ErrorMsg.BASIC_CODE_REQUIRED)
    private String orderNo;

    /** 供应商ID */
    private Long supplierId;

    /** 下单日期 */
    private LocalDate orderDate;

    /** 预计到货日期 */
    private LocalDate expectedDate;

    /** 状态：1 草稿 2 已确认 3 部分到货 4 已完成 5 已作废 */
    private Integer status;

    /** 备注 */
    private String remark;

    /** 订单明细 */
    @NotEmpty(message = ErrorMsg.STOCK_IN_ITEM_EMPTY)
    @Valid
    private List<PurchaseOrderItemDTO> items;
}
