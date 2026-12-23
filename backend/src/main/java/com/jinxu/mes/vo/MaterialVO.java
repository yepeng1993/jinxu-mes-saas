package com.jinxu.mes.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 物料档案响应 VO（含板材字段 + 分类名称）
 */
@Data
public class MaterialVO {

    private Long id;
    private Long tenantId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Boolean isDeleted;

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

    /** 单张重量 kg */
    private BigDecimal sheetWeight;

    /** 1吨 = ?张 */
    private BigDecimal tonToSheet;

    /** 参考单价 */
    private BigDecimal unitPrice;

    /** 图片 */
    private String imageUrl;

    /** 备注 */
    private String remark;

    /** 分类名称（join 展示） */
    private String categoryName;
}
