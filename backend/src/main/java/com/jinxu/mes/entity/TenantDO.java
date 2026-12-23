package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 租户
 * 注意：t_tenant 自身不含 tenant_id 列，故不继承 BaseDO
 */
@Data
@TableName("t_tenant")
public class TenantDO implements Serializable {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String tenantCode;
    private String tenantName;
    private Boolean saasMode;
    private String industryPackage;
    private String contactName;
    private String contactPhone;
    private LocalDateTime expireAt;
    /** 1=正常 2=冻结 */
    private Integer status;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @TableLogic
    private Boolean isDeleted;
}
