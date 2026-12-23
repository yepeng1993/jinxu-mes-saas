package com.jinxu.mes.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 工序下拉 VO */
@Data
public class ProcessVO {
    private Long id;
    private Long tenantId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Boolean isDeleted;
    private String processCode;
    private String processName;
    private BigDecimal unitPrice;
    private BigDecimal standardTime;
    private Boolean isOutsource;
    private String remark;
}
