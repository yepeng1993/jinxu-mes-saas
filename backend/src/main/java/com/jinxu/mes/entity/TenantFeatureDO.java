package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;

/**
 * 租户功能开关（t_tenant_feature）
 * <p>注意：该表无 created_at / updated_at / is_deleted 列，故不继承 BaseDO。</p>
 */
@Data
@TableName("t_tenant_feature")
public class TenantFeatureDO implements Serializable {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField(fill = FieldFill.INSERT)
    private Long tenantId;

    private String featureCode;
    private Boolean enabled;
}
