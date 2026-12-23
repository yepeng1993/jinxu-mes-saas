package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 采购订单明细（t_purchase_order_item）
 * <p>明细表无 tenant_id / created_at / updated_at / is_deleted，不继承 BaseDO。</p>
 * <p>板材：录入吨，系统自动换算张（quantity_ton / quantity_sheet）。</p>
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("t_purchase_order_item")
public class PurchaseOrderItemDO {

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属采购订单 */
    private Long orderId;

    /** 物料ID */
    private Long materialId;

    /** 数量（基本单位） */
    private BigDecimal quantity;

    /** 单价 */
    private BigDecimal unitPrice;

    /** 金额 = 数量 × 单价 */
    private BigDecimal amount;

    /** 吨（板材） */
    private BigDecimal quantityTon;

    /** 张数（板材） */
    private BigDecimal quantitySheet;

    /** 备注 */
    private String remark;
}
