package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;

/**
 * 角色-权限关联（t_role_permission，复合主键 role_id + perm_id）
 * <p>本演示将「菜单勾选」的菜单 id 存于 perm_id（与 t_permission.id 对齐）。</p>
 */
@Data
@TableName("t_role_permission")
public class RolePermissionDO implements Serializable {

    private Long roleId;
    private Long permId;
}
