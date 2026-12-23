package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 库存流水（t_stock_flow）
 * ★ R4 红线：任一 t_stock 变动必有流水，且 SUM(quantity) 按物料/仓库/库位/批次可加总对平
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_stock_flow")
public class StockFlowDO extends BaseDO {

    /** 仓库 */
    private Long warehouseId;

    /** 库位 */
    private Long locationId;

    /** 物料ID */
    private Long materialId;

    /** 批次号 */
    private String batchNo;

    /** 业务类型：STOCK_IN / ISSUE / CANCEL_IN / CANCEL_OUT / RETURN */
    private String bizType;

    /** 来源单据头 id */
    private Long bizId;

    /** 来源单据号 */
    private String bizNo;

    /** 带符号数量：+入 −出 */
    private BigDecimal quantity;

    /** 带符号吨变动量 */
    private BigDecimal quantityTon;

    /** 带符号张变动量 */
    private BigDecimal quantitySheet;

    /** 变动前结存数量 */
    private BigDecimal beforeQty;

    /** 变动后结存数量 */
    private BigDecimal afterQty;

    /** 单位成本 */
    private BigDecimal unitCost;

    /** 操作人 */
    private Long operatorId;

    /** 备注 */
    private String remark;
}
