package com.jinxu.mes.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * BOM 响应 VO
 */
@Data
public class BomVO {

    private Long id;
    private Long tenantId;

    private Long productId;
    private Long parentBomId;
    private Long materialId;
    private BigDecimal quantity;
    private BigDecimal scrapRate;
    private String remark;
}
