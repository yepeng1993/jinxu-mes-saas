package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 送货单明细（t_delivery_note_item）
 * <p>明细表无 tenant_id / created_at / updated_at / is_deleted，不继承 BaseDO。</p>
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("t_delivery_note_item")
public class DeliveryNoteItemDO {

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属送货单 */
    private Long noteId;

    /** 物料ID */
    private Long materialId;

    /** 数量 */
    private BigDecimal quantity;

    /** 备注 */
    private String remark;
}
