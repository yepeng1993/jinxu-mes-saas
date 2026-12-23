package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 入库单明细（t_stock_in_item）
 * 板材口径：quantity = 张数（基本单位），quantity_sheet = 张数（冗余），quantity_ton = 吨，unit_cost = 元/张
 * 非板材：quantity = 数量，quantity_ton / quantity_sheet 为空
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_stock_in_item")
public class StockInItemDO extends BaseDO {

    /** 所属入库单 */
    private Long stockInId;

    /** 物料ID */
    private Long materialId;

    /** 数量（板材=张数，即基本单位） */
    private BigDecimal quantity;

    /** 吨（板材） */
    private BigDecimal quantityTon;

    /** 张数（板材，冗余 = quantity） */
    private BigDecimal quantitySheet;

    /** 批次号 */
    private String batchNo;

    /** 单位成本（元/基本单位，板材=元/张） */
    private BigDecimal unitCost;

    /** 库位 */
    private Long locationId;

    /** 备注 */
    private String remark;
}
