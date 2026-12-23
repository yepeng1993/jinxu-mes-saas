package com.jinxu.mes.dto;

import com.jinxu.mes.common.exception.ErrorMsg;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 工序新增/更新请求 DTO
 * 字段名与前端原请求体 key 一致
 */
@Data
public class ProcessSaveDTO {

    /** 主键（为空=新增） */
    private Long id;

    /** 工序编码 */
    @NotBlank(message = ErrorMsg.BASIC_CODE_REQUIRED)
    private String processCode;

    /** 工序名称 */
    @NotBlank(message = ErrorMsg.BASIC_NAME_REQUIRED)
    private String processName;

    /** 加工单价 */
    private BigDecimal unitPrice;

    /** 标准工时 */
    private BigDecimal standardTime;

    /** 是否外协工序 */
    private Boolean isOutsource;

    /** 备注 */
    private String remark;
}
