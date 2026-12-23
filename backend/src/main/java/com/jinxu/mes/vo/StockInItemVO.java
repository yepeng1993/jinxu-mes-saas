package com.jinxu.mes.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 入库明细 VO（t_stock_in_item 全字段） */
@Data
public class StockInItemVO {
    private Long id;
    private Long tenantId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Boolean isDeleted;
    /** 所属入库单 */
    private Long stockInId;
    private Long materialId;
    private BigDecimal quantity;
    private BigDecimal quantityTon;
    private BigDecimal quantitySheet;
    private String batchNo;
    private BigDecimal unitCost;
    private Long locationId;
    private String remark;
}
