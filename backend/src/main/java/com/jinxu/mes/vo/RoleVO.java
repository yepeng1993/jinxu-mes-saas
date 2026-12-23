package com.jinxu.mes.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/** 角色 VO */
@Data
public class RoleVO {
    private Long id;
    private Long tenantId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Boolean isDeleted;
    private String roleCode;
    private String roleName;
    private String description;
    /** 已勾选的菜单（权限）id */
    private List<Long> menuIds;
}
