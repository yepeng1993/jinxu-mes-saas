package com.jinxu.mes.vo;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** 出库单 VO（t_stock_out 全字段 + 明细） */
@Data
public class StockOutVO {
    private Long id;
    private Long tenantId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Boolean isDeleted;
    private String docNo;
    private String docType;
    private String refOrderNo;
    private Long warehouseId;
    private LocalDate outDate;
    private String remark;
    private Integer status;
    private Long createdBy;
    /** 出库明细 */
    private List<StockOutItemVO> items;
}
