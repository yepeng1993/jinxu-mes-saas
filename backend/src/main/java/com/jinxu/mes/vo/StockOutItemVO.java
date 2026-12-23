package com.jinxu.mes.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 出库明细 VO（t_stock_out_item 全字段） */
@Data
public class StockOutItemVO {
    private Long id;
    private Long tenantId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Boolean isDeleted;
    /** 所属出库单 */
    private Long stockOutId;
    private Long materialId;
    /** 余料ID */
    private Long remnantId;
    private BigDecimal quantity;
    private String batchNo;
    private Long locationId;
    private BigDecimal unitCost;
    private String remark;
}
