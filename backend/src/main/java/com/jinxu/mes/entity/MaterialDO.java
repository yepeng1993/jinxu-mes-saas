package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 物料档案（核心：含板材扩展字段）
 * ★ 差异化：原生支持板材材质/厚度/幅面/自动单重
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_material")
public class MaterialDO extends BaseDO {

    /** ★ R1 换算唯一口径：1 吨 = 1000 kg（分散在多处，禁止内联硬编码 1000） */
    public static final BigDecimal KG_PER_TON = new BigDecimal("1000");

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

    /** ★ 是否板材 */
    private Boolean isPlate;

    // --- 板材专属 ---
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

    /** 单张重量 kg（自动计算） */
    private BigDecimal sheetWeight;

    /** 1吨 = ?张（自动换算） */
    private BigDecimal tonToSheet;

    /** 参考单价 */
    private BigDecimal unitPrice;

    /** 图片 */
    private String imageUrl;

    /** 备注 */
    private String remark;

    // ===== 自动计算方法 =====

    /**
     * 计算单张重量 (kg)
     * 厚(mm) × 宽(mm) × 长(mm) × 密度(g/cm³) / 1_000_000
     */
    public void calcSheetWeight() {
        if (!Boolean.TRUE.equals(isPlate) || thicknessMm == null
                || widthMm == null || lengthMm == null || density == null) {
            return;
        }
        // kg = thickness_mm * width_mm * length_mm * density(g/cm³) / 1e6
        // 因为: volume(cm³) = mm*mm*mm / 1000;  weight(g) = volume * density
        // 合并: weight(kg) = thickness * width * length * density / 1e6
        this.sheetWeight = thicknessMm.multiply(widthMm)
                .multiply(lengthMm)
                .multiply(density)
                .divide(BigDecimal.valueOf(1_000_000L), 3, BigDecimal.ROUND_HALF_UP);

        // 1吨 = 1000kg，所以 tonToSheet = 1000 / sheetWeight
        if (sheetWeight.compareTo(BigDecimal.ZERO) > 0) {
            this.tonToSheet = KG_PER_TON
                    .divide(sheetWeight, 2, BigDecimal.ROUND_HALF_UP);
        }
    }

    /**
     * 吨 → 张换算
     * @param tons 吨数
     * @return 对应张数
     */
    public BigDecimal tonToSheet(BigDecimal tons) {
        if (!Boolean.TRUE.equals(isPlate) || tonToSheet == null) {
            return BigDecimal.ZERO;
        }
        return tons.multiply(tonToSheet);
    }

    /**
     * 张 → 吨换算
     * @param sheets 张数
     * @return 对应吨数
     */
    public BigDecimal sheetToTon(BigDecimal sheets) {
        if (!Boolean.TRUE.equals(isPlate) || sheetWeight == null) {
            return BigDecimal.ZERO;
        }
        return sheets.multiply(sheetWeight).divide(KG_PER_TON, 4, BigDecimal.ROUND_HALF_UP);
    }
}
