package com.jinxu.mes.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 销售订单视图对象（含明细与客户名称）
 */
@Data
public class SalesOrderVO {

    /** 主键 */
    private Long id;

    /** 订单编号 */
    private String orderNo;

    /** 客户ID */
    private Long customerId;

    /** 客户名称（解析后） */
    private String customerName;

    /** 下单日期 */
    private LocalDate orderDate;

    /** 交货日期 */
    private LocalDate deliveryDate;

    /** 订单总金额（明细汇总） */
    private BigDecimal totalAmount;

    /** 定金/预收款 */
    private BigDecimal depositAmount;

    /** 状态 */
    private Integer status;

    /** 备注 */
    private String remark;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /** 明细 */
    private List<SalesOrderItemVO> items;
}
