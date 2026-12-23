package com.jinxu.mes.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 采购入库明细视图对象（含物料编码/名称）
 */
@Data
public class PurchaseReceiptItemVO {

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

    /** 吨（板材） */
    private BigDecimal quantityTon;

    /** 张数（板材） */
    private BigDecimal quantitySheet;

    /** 批次号 */
    private String batchNo;

    /** 备注 */
    private String remark;
}
