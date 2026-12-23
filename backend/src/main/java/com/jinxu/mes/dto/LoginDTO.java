package com.jinxu.mes.dto;

import com.jinxu.mes.common.exception.ErrorMsg;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/** 登录 DTO */
@Data
public class LoginDTO {
    @NotBlank(message = ErrorMsg.TENANT_CODE_REQUIRED)
    private String tenantCode;
    @NotBlank(message = ErrorMsg.USERNAME_REQUIRED)
    private String username;
    @NotBlank(message = ErrorMsg.PASSWORD_REQUIRED)
    private String password;
}
