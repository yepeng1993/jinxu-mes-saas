package com.jinxu.mes.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 产品 BOM 用料响应 VO（含物料名称/规格/单位，供前端带出用料）
 */
@Data
public class ProductBomVO {

    /** BOM 行主键 */
    private Long id;

    /** 所属产品ID */
    private Long productId;

    /** 物料ID */
    private Long materialId;

    /** 物料编码 */
    private String materialCode;

    /** 物料名称 */
    private String materialName;

    /** 规格 */
    private String spec;

    /** 单位 */
    private String unit;

    /** 用量 */
    private BigDecimal quantity;

    /** 损耗率 */
    private BigDecimal scrapRate;

    /** 备注 */
    private String remark;
}
