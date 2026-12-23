package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 领料出库明细（t_stock_out_item）
 * 板材口径：quantity = 张数；unit_cost = 元/张（取扣减前 t_stock.avg_unit_cost）
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_stock_out_item")
public class StockOutItemDO extends BaseDO {

    /** 所属出库单 */
    private Long stockOutId;

    /** 物料ID */
    private Long materialId;

    /** 余料ID（领料可直接选余料） */
    private Long remnantId;

    /** 数量（板材=张数） */
    private BigDecimal quantity;

    /** 批次号 */
    private String batchNo;

    /** 库位 */
    private Long locationId;

    /** 单位成本（元/基本单位，取扣减前移动加权均价） */
    private BigDecimal unitCost;

    /** 备注 */
    private String remark;
}
