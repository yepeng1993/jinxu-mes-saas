package com.jinxu.mes.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 余料台账响应 VO（余料表字段 + 物料/工单/仓库 展示名）
 */
@Data
public class RemnantVO {

    private Long id;
    private Long tenantId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Boolean isDeleted;

    /** 余料编号 */
    private String remnantNo;

    /** 来源工单ID */
    private Long sourceOrderId;

    /** 原板材物料ID */
    private Long materialId;

    /** 材质快照 */
    private String materialGrade;

    /** 厚度快照 mm */
    private BigDecimal thicknessMm;

    /** 剩余幅宽 mm */
    private BigDecimal widthMm;

    /** 剩余长度 mm */
    private BigDecimal lengthMm;

    /** 估算重量 kg */
    private BigDecimal weightKg;

    /** 仓库 */
    private Long warehouseId;

    /** 库位 */
    private Long locationId;

    /** 状态：1可用 2已领用 3已报废 */
    private Integer status;

    /** 是否自动生成（true=下料自动 false=手动登记） */
    private Boolean isAutoGen;

    /** 被哪个出库单领用 */
    private Long usedByOutId;

    private String remark;

    /** 物料编码（展示） */
    private String materialCode;

    /** 物料名称（展示） */
    private String materialName;

    /** 来源工单号（展示） */
    private String sourceOrderNo;

    /** 仓库名称（展示） */
    private String warehouseName;
}
