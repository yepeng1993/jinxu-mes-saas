package com.jinxu.mes.vo;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** 入库单 VO（t_stock_in 全字段 + 明细） */
@Data
public class StockInVO {
    private Long id;
    private Long tenantId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Boolean isDeleted;
    private String docNo;
    private String docType;
    private String refOrderNo;
    private Long warehouseId;
    private LocalDate inDate;
    private String remark;
    private Integer status;
    private Long createdBy;
    /** 入库明细 */
    private List<StockInItemVO> items;
}
