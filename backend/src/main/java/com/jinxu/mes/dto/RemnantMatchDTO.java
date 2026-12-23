package com.jinxu.mes.dto;

import com.jinxu.mes.common.exception.ErrorMsg;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 余料优先选料（智能选料）请求 DTO
 *
 * <p>用户输入「零件尺寸（幅宽×长度）+ 数量 + 板材物料（或材质+厚度）」，
 * 服务端据此从可用余料中筛选可容纳该零件的余料，并按「够用且最小」优先排序。</p>
 *
 * <p>物流匹配口径：{@code materialId} 非空时按该板材物料匹配；
 * 为空时退化为按 {@code materialGrade}（材质）与 {@code thicknessMm}（厚度）匹配。</p>
 */
@Data
public class RemnantMatchDTO {

    /** 板材物料ID（可空；为空则按材质+厚度匹配） */
    private Long materialId;

    /** 材质（可空，materialId 为空时生效） */
    private String materialGrade;

    /** 厚度 mm（可空，materialId 为空时生效） */
    private BigDecimal thicknessMm;

    /** 零件幅宽 mm（必填，须大于 0） */
    @NotNull(message = ErrorMsg.REMNANT_MATCH_PART_SIZE_REQUIRED)
    @DecimalMin(value = "0", inclusive = false, message = ErrorMsg.REMNANT_MATCH_PART_SIZE_INVALID)
    private BigDecimal partWidthMm;

    /** 零件长度 mm（必填，须大于 0） */
    @NotNull(message = ErrorMsg.REMNANT_MATCH_PART_SIZE_REQUIRED)
    @DecimalMin(value = "0", inclusive = false, message = ErrorMsg.REMNANT_MATCH_PART_SIZE_INVALID)
    private BigDecimal partLengthMm;

    /** 需求数量（可空，默认 1，须大于 0） */
    @Positive(message = ErrorMsg.QTY_MUST_POSITIVE)
    private Integer quantity;

    /** 是否允许 90° 旋转摆放（可空，默认 true） */
    private Boolean allowRotate;
}
