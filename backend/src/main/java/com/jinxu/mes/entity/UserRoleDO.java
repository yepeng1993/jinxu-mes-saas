package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 用户-角色关联（t_user_role，复合主键 user_id + role_id）
 */
@Data
@TableName("t_user_role")
public class UserRoleDO {
    private Long userId;
    private Long roleId;
}
