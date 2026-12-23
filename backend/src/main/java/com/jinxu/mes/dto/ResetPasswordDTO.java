package com.jinxu.mes.dto;

import com.jinxu.mes.common.exception.ErrorMsg;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 重置密码请求 DTO
 */
@Data
public class ResetPasswordDTO {

    /** 新密码 */
    @NotBlank(message = ErrorMsg.PASSWORD_REQUIRED)
    private String password;
}
