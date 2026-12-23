package com.jinxu.mes.dto;

import com.jinxu.mes.common.exception.ErrorMsg;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.time.LocalDate;

/**
 * 模具档案新增/更新请求 DTO
 * 字段名与前端原请求体 key 一致
 */
@Data
public class MoldSaveDTO {

    /** 主键（为空=新增） */
    private Long id;

    /** 模具编号 */
    @NotBlank(message = ErrorMsg.BASIC_CODE_REQUIRED)
    private String moldCode;

    /** 模具名称 */
    @NotBlank(message = ErrorMsg.BASIC_NAME_REQUIRED)
    private String moldName;

    /** 适用产品ID（可空） */
    private Long productId;

    /** 类型 DIE/PUNCH/FIXTURE */
    private String type;

    /** 预警冲次（可选；填定时不小于 0） */
    @Min(value = 0, message = ErrorMsg.BASIC_STROKE_INVALID)
    private Long warningStroke;

    /** 最大冲次（可选；填定时不小于 0） */
    @Min(value = 0, message = ErrorMsg.BASIC_STROKE_INVALID)
    private Long maxStroke;

    /** 累计冲次（可选；填定时不小于 0） */
    @Min(value = 0, message = ErrorMsg.BASIC_STROKE_INVALID)
    private Long currentStroke;

    /** 状态 1正常 2维修中 3停用 4报废 */
    private Integer status;

    /** 存放位置 */
    private String location;

    /** 采购日期 */
    private LocalDate purchaseDate;

    /** 备注 */
    private String remark;
}
