package com.jinxu.mes.vo;

import lombok.Data;

import java.time.LocalDateTime;

/** 客户下拉 VO */
@Data
public class CustomerVO {
    private Long id;
    private Long tenantId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Boolean isDeleted;
    private String customerCode;
    private String customerName;
    private String contactName;
    private String contactPhone;
    private String contactEmail;
    private String address;
    private String settleMethod;
    private String taxNo;
    private String remark;
}
