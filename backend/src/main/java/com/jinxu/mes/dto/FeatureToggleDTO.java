package com.jinxu.mes.dto;

import com.jinxu.mes.common.exception.ErrorMsg;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 功能开关切换请求 DTO
 */
@Data
public class FeatureToggleDTO {

    /** 功能码 */
    @NotBlank(message = ErrorMsg.BASIC_CODE_REQUIRED)
    private String featureCode;

    /** 是否启用 */
    @NotNull(message = ErrorMsg.BASIC_NAME_REQUIRED)
    private Boolean enabled;
}
