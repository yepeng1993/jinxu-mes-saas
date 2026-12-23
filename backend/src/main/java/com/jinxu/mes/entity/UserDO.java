package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 用户（租户内多角色） */
@Data @EqualsAndHashCode(callSuper = true) @TableName("t_user")
public class UserDO extends BaseDO {
    private String username;
    private String passwordHash;
    private String realName;
    private String phone;
    private String email;
    private String roleType; // ADMIN/INTERNAL/WAREHOUSE/ENGINEER/WORKER/BOSS
    private Integer status;
}
