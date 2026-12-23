package com.jinxu.mes.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 送货单明细视图对象（含物料编码/名称）
 */
@Data
public class DeliveryNoteItemVO {

    /** 主键 */
    private Long id;

    /** 物料ID */
    private Long materialId;

    /** 物料编码（解析后） */
    private String materialCode;

    /** 物料名称（解析后） */
    private String materialName;

    /** 数量 */
    private BigDecimal quantity;

    /** 备注 */
    private String remark;
}
