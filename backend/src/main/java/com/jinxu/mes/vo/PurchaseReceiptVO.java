package com.jinxu.mes.vo;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 采购入库视图对象（含明细、供应商名称、仓库名称、关联采购单号）
 */
@Data
public class PurchaseReceiptVO {

    /** 主键 */
    private Long id;

    /** 入库单号 */
    private String receiptNo;

    /** 关联采购订单ID */
    private Long purchaseOrderId;

    /** 采购订单编号（解析后） */
    private String purchaseOrderNo;

    /** 供应商ID */
    private Long supplierId;

    /** 供应商名称（解析后） */
    private String supplierName;

    /** 入库日期 */
    private LocalDate receiptDate;

    /** 入库仓库ID */
    private Long warehouseId;

    /** 仓库名称（解析后） */
    private String warehouseName;

    /** 状态 */
    private Integer status;

    /** 备注 */
    private String remark;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /** 明细 */
    private List<PurchaseReceiptItemVO> items;
}
