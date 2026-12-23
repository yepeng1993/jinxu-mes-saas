package com.jinxu.mes.vo;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 送货单视图对象（含明细、客户名称、关联销售单号）
 */
@Data
public class DeliveryNoteVO {

    /** 主键 */
    private Long id;

    /** 送货单号 */
    private String noteNo;

    /** 关联销售订单ID */
    private Long salesOrderId;

    /** 销售订单编号（解析后） */
    private String salesOrderNo;

    /** 客户ID */
    private Long customerId;

    /** 客户名称（解析后） */
    private String customerName;

    /** 送货日期 */
    private LocalDate deliveryDate;

    /** 签收人 */
    private String signedBy;

    /** 签收时间 */
    private LocalDateTime signedAt;

    /** 状态 */
    private Integer status;

    /** 备注 */
    private String remark;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /** 明细 */
    private List<DeliveryNoteItemVO> items;
}
