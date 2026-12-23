package com.jinxu.mes.vo;

import lombok.Data;

import java.math.BigDecimal;

/** 库存报表 VO（按物料 + 仓库聚合） */
@Data
public class StockReportVO {

    /** 物料编码 */
    private String materialCode;

    /** 物料名称 */
    private String materialName;

    /** 仓库名称 */
    private String warehouseName;

    /** 结存数量 */
    private BigDecimal quantity;
}
