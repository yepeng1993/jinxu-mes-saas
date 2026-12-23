package com.jinxu.mes.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 废料登记响应 VO
 */
@Data
public class WasteVO {

    private Long id;
    private Long tenantId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Boolean isDeleted;

    private String wasteNo;
    private Long orderId;
    private Long materialId;
    private Long remnantId;
    private String reason;
    private BigDecimal quantity;
    private BigDecimal weightKg;
    private String remark;
    private Long createdBy;
}
