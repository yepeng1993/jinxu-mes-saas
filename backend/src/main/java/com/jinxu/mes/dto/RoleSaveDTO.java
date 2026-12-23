package com.jinxu.mes.dto;

import com.jinxu.mes.common.exception.ErrorMsg;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.List;

/**
 * 角色新增/更新请求 DTO
 */
@Data
public class RoleSaveDTO {

    /** 主键（为空=新增） */
    private Long id;

    /** 角色编码 */
    @NotBlank(message = ErrorMsg.BASIC_CODE_REQUIRED)
    private String roleCode;

    /** 角色名称 */
    @NotBlank(message = ErrorMsg.BASIC_NAME_REQUIRED)
    private String roleName;

    /** 描述 */
    private String description;

    /** 勾选的菜单（权限）id 集合 */
    private List<Long> menuIds;
}
