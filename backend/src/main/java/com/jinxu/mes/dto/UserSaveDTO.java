package com.jinxu.mes.dto;

import com.jinxu.mes.common.exception.ErrorMsg;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

/**
 * 用户新增/更新请求 DTO
 */
@Data
public class UserSaveDTO {

    /** 主键（为空=新增） */
    private Long id;

    /** 登录名 */
    @NotBlank(message = ErrorMsg.USERNAME_REQUIRED)
    private String username;

    /** 密码（新增必填，更新留空表示不改） */
    private String password;

    /** 姓名 */
    private String realName;

    /** 手机号（可选；填写时须为手机号或带区号座机） */
    @Pattern(regexp = "^$|^1[3-9]\\d{9}$|^0\\d{2,3}-?\\d{3,4}-?\\d{4}$",
            message = ErrorMsg.BASIC_PHONE_INVALID)
    private String phone;

    /** 邮箱（可选；填写时须为合法邮箱） */
    @Email(message = ErrorMsg.BASIC_EMAIL_INVALID)
    private String email;

    /** 角色类型 ADMIN/INTERNAL/WAREHOUSE/ENGINEER/WORKER/BOSS */
    private String roleType;

    /** 状态 1=正常 0=禁用 */
    private Integer status;
}
