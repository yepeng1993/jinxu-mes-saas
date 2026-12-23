package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 库存盘点明细（t_stock_check_item）
 * 表无 tenant_id / 审计列 / 逻辑删除，故不继承 BaseDO，明细随单整体替换（物理删除）
 */
@Data
@TableName("t_stock_check_item")
public class StockCheckItemDO {

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属盘点单 */
    private Long checkId;

    /** 物料ID */
    private Long materialId;

    /** 系统数量 */
    private BigDecimal systemQty;

    /** 实盘数量 */
    private BigDecimal actualQty;

    /** 差异数量 = actual_qty - system_qty */
    private BigDecimal diffQty;
}
