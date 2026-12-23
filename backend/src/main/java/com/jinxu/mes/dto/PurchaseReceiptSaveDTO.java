package com.jinxu.mes.dto;

import com.jinxu.mes.common.exception.ErrorMsg;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

/**
 * 采购入库新增/更新请求 DTO（单据头 + 明细行）
 */
@Data
public class PurchaseReceiptSaveDTO {

    /** 主键（为空=新增） */
    private Long id;

    /** 入库单号（前端生成默认值，后端校验同租户唯一） */
    @NotBlank(message = ErrorMsg.BASIC_CODE_REQUIRED)
    private String receiptNo;

    /** 关联采购订单（可空） */
    private Long purchaseOrderId;

    /** 供应商ID */
    private Long supplierId;

    /** 入库日期 */
    private LocalDate receiptDate;

    /** 入库仓库ID */
    private Long warehouseId;

    /** 状态：1 已作废 / 2 已入库 */
    private Integer status;

    /** 备注 */
    private String remark;

    /** 入库明细 */
    @NotEmpty(message = ErrorMsg.STOCK_IN_ITEM_EMPTY)
    @Valid
    private List<PurchaseReceiptItemDTO> items;
}
