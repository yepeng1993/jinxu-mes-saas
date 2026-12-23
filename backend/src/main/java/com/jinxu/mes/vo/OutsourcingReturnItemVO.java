package com.jinxu.mes.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 外协回料明细 VO
 */
@Data
public class OutsourcingReturnItemVO {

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
