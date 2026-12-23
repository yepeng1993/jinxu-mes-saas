package com.jinxu.mes.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 采购订单视图对象（含明细与供应商名称）
 */
@Data
public class PurchaseOrderVO {

    /** 主键 */
    private Long id;

    /** 订单编号 */
    private String orderNo;

    /** 供应商ID */
    private Long supplierId;

    /** 供应商名称（解析后） */
    private String supplierName;

    /** 下单日期 */
    private LocalDate orderDate;

    /** 预计到货日期 */
    private LocalDate expectedDate;

    /** 订单总金额（明细汇总） */
    private BigDecimal totalAmount;

    /** 状态 */
    private Integer status;

    /** 备注 */
    private String remark;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /** 明细 */
    private List<PurchaseOrderItemVO> items;
}
