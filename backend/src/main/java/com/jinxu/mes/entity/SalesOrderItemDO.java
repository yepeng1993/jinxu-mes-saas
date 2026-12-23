package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 销售订单明细 */
@Data @EqualsAndHashCode(callSuper = false) @TableName("t_sales_order_item")
public class SalesOrderItemDO {
    private Long id;
    private Long orderId;
    private Long materialId;
    private String materialSpec;
    private java.math.BigDecimal quantity;
    private java.math.BigDecimal unitPrice;
    private java.math.BigDecimal amount;
    private String remark;
}
