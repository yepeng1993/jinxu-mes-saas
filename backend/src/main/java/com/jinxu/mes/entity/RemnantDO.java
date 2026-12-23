package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * ★ 余料台账（核心差异化模块）
 * 下料完工自动生成；也支持手动登记
 * 领料时可直接选余料出库
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_remnant")
public class RemnantDO extends BaseDO {

    /** 余料编号（自动生成，带 YL 前缀） */
    private String remnantNo;

    /** 来源工单ID */
    private Long sourceOrderId;

    /** 原板材物料ID */
    private Long materialId;

    /** 材质快照（避免物料改了余料跟着变） */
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

    /**
     * 估算重量（用于 auto_gen）
     * 公式：厚度 × 剩余宽 × 剩余长 × 密度 / 1e6
     */
    public void calcWeight(BigDecimal density) {
        if (thicknessMm == null || widthMm == null || lengthMm == null || density == null) {
            return;
        }
        this.weightKg = thicknessMm.multiply(widthMm)
                .multiply(lengthMm)
                .multiply(density)
                .divide(BigDecimal.valueOf(1_000_000L), 3, BigDecimal.ROUND_HALF_UP);
    }
}
