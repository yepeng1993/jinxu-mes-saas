package com.jinxu.mes.vo;

import lombok.Data;

import java.time.LocalDateTime;

/** 仓库下拉 VO */
@Data
public class WarehouseVO {
    private Long id;
    private Long tenantId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Boolean isDeleted;
    private String warehouseCode;
    private String warehouseName;
    private String warehouseType;
    private String address;
    private Long managerId;
}
