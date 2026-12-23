package com.jinxu.mes.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 物料下拉选项 VO（轻量）
 * <p>
 * 仅承载下拉选择与板材换算所需字段，供前端选择器使用，
 * 替代按分页接口拉全量导致的静默截断（评审项 C-4）。
 */
@Data
public class MaterialOptionVO {

    /** 物料ID */
    private Long id;

    /** 物料编码 */
    private String materialCode;

    /** 物料名称 */
    private String materialName;

    /** 1 吨 = ? 张（板材换算系数，非板材为 null） */
    private BigDecimal tonToSheet;
}
