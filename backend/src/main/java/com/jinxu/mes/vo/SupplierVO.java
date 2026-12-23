package com.jinxu.mes.vo;

import lombok.Data;

import java.time.LocalDateTime;

/** 供应商下拉 VO */
@Data
public class SupplierVO {
    private Long id;
    private Long tenantId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Boolean isDeleted;
    private String supplierCode;
    private String supplierName;
    private String contactName;
    private String contactPhone;
    private String contactEmail;
    private String address;
    private String supplyType;
    private String remark;
}
