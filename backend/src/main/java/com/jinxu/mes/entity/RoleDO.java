package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 角色（t_role）
 * <p>注意：t_role 无 updated_at / is_deleted 列，故不继承 BaseDO（与 TenantDO 同理）。</p>
 */
@Data
@TableName("t_role")
public class RoleDO implements Serializable {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 租户隔离 */
    @TableField(fill = FieldFill.INSERT)
    private Long tenantId;

    private String roleCode;
    private String roleName;
    private String description;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
