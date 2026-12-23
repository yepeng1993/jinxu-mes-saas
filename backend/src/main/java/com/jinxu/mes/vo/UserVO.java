package com.jinxu.mes.vo;

import lombok.Data;

import java.time.LocalDateTime;

/** 用户 VO（不含密码） */
@Data
public class UserVO {
    private Long id;
    private Long tenantId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Boolean isDeleted;
    private String username;
    private String realName;
    private String phone;
    private String email;
    private String roleType;
    private Integer status;
}
