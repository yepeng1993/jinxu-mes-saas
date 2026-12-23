package com.jinxu.mes.dto;

import com.jinxu.mes.common.exception.ErrorMsg;
import jakarta.validation.constraints.DecimalMin;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 余料手动登记请求 DTO
 * 字段名与前端原请求体 key 一致
 */
@Data
public class RemnantCreateDTO {

    /** 原板材物料ID */
    private Long materialId;

    /** 来源工单ID */
    private Long sourceOrderId;

    /** 剩余幅宽 mm */
    @DecimalMin(value = "0", message = ErrorMsg.REMNANT_WIDTH_NON_NEGATIVE)
    private BigDecimal widthMm;

    /** 剩余长度 mm */
    @DecimalMin(value = "0", message = ErrorMsg.REMNANT_LENGTH_NON_NEGATIVE)
    private BigDecimal lengthMm;

    /** 仓库 */
    private Long warehouseId;

    /** 库位 */
    private Long locationId;

    /** 材质快照 */
    private String materialGrade;

    /** 厚度快照 mm */
    @DecimalMin(value = "0", message = ErrorMsg.QTY_NON_NEGATIVE)
    private BigDecimal thicknessMm;

    /** 备注 */
    private String remark;
}
