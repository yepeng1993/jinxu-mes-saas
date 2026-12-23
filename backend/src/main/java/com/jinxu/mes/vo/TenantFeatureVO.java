package com.jinxu.mes.vo;

import lombok.Data;

import java.time.LocalDateTime;

/** 租户功能开关 VO */
@Data
public class TenantFeatureVO {
    private Long id;
    private Long tenantId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Boolean isDeleted;
    private String featureCode;
    private String featureName;
    /** 当前租户是否启用 */
    private Boolean enabled;
}
