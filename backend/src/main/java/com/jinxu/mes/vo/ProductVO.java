package com.jinxu.mes.vo;

import lombok.Data;

import java.time.LocalDateTime;

/** 产品下拉 VO */
@Data
public class ProductVO {
    private Long id;
    private Long tenantId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Boolean isDeleted;
    private String productCode;
    private String productName;
    private String spec;
    private String category;
    private String unit;
    private String imageUrl;
    private String remark;
}
