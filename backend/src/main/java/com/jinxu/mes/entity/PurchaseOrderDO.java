package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 采购订单 */
@Data @EqualsAndHashCode(callSuper = true) @TableName("t_purchase_order")
public class PurchaseOrderDO extends BaseDO {
    private String orderNo;
    private Long supplierId;
    private java.time.LocalDate orderDate;
    private java.time.LocalDate expectedDate;
    private java.math.BigDecimal totalAmount;
    private String remark;
    private Integer status;
    /** 创建人 */
    private Long createdBy;
}
