package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 外协回料明细（t_outsourcing_return_item）
 * 注意：该表无 tenant_id / is_deleted 列，故不继承 BaseDO
 */
@Data
@TableName("t_outsourcing_return_item")
public class OutsourcingReturnItemDO {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属回料单 */
    private Long returnId;

    /** 物料ID */
    private Long materialId;

    /** 数量 */
    private BigDecimal quantity;

    /** 备注 */
    private String remark;
}
