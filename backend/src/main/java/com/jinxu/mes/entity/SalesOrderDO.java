package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 销售订单 */
@Data @EqualsAndHashCode(callSuper = true) @TableName("t_sales_order")
public class SalesOrderDO extends BaseDO {
    private String orderNo;
    private Long customerId;
    private java.time.LocalDate orderDate;
    private java.time.LocalDate deliveryDate;
    private java.math.BigDecimal totalAmount;
    /** 定金/预收款 */
    private java.math.BigDecimal depositAmount;
    private String remark;
    private Integer status;
    /** 创建人 */
    private Long createdBy;
}
