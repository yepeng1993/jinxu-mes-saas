package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 采购入库明细（t_purchase_receipt_item）
 * <p>明细表无 tenant_id / created_at / updated_at / is_deleted，不继承 BaseDO。</p>
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("t_purchase_receipt_item")
public class PurchaseReceiptItemDO {

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属采购入库单 */
    private Long receiptId;

    /** 物料ID */
    private Long materialId;

    /** 数量（基本单位） */
    private BigDecimal quantity;

    /** 吨（板材） */
    private BigDecimal quantityTon;

    /** 张数（板材） */
    private BigDecimal quantitySheet;

    /** 批次号 */
    private String batchNo;

    /** 备注 */
    private String remark;
}
