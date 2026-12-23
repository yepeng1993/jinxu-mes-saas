package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 采购入库 */
@Data @EqualsAndHashCode(callSuper = true) @TableName("t_purchase_receipt")
public class PurchaseReceiptDO extends BaseDO {
    private String receiptNo;
    private Long purchaseOrderId;
    private Long supplierId;
    private java.time.LocalDate receiptDate;
    private Long warehouseId;
    private String remark;
    private Integer status;
    /** 创建人 */
    private Long createdBy;
}
