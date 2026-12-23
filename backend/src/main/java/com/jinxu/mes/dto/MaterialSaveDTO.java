package com.jinxu.mes.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 物料新增/更新请求 DTO（含板材扩展字段）
 * 字段名与前端原请求体 key 一致
 */
@Data
public class MaterialSaveDTO {

    /** 主键（为空=新增） */
    private Long id;

    /** 物料编码 */
    private String materialCode;

    /** 物料名称 */
    private String materialName;

    /** 分类ID */
    private Long categoryId;

    /** 规格 */
    private String spec;

    /** 库存/领用单位 */
    private String unit;

    /** 采购单位（板材用 吨） */
    private String purchaseUnit;

    /** 安全库存 */
    private BigDecimal safetyStock;

    /** 是否板材 */
    private Boolean isPlate;

    /** 材质：Q235 / SPCC / 304 ... */
    private String materialGrade;

    /** 厚度 mm */
    private BigDecimal thicknessMm;

    /** 幅宽 mm */
    private BigDecimal widthMm;

    /** 长度 mm */
    private BigDecimal lengthMm;

    /** 密度 g/cm³ */
    private BigDecimal density;

    /** 参考单价 */
    private BigDecimal unitPrice;

    /** 图片 */
    private String imageUrl;

    /** 备注 */
    private String remark;
}
