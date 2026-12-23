package com.jinxu.mes.vo;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 库存盘点单响应 VO（含明细）
 */
@Data
public class StockCheckVO {

    private Long id;
    private Long tenantId;
    private LocalDateTime createdAt;

    private String checkNo;
    private Long warehouseId;
    private LocalDate checkDate;
    private Integer status;

    /** 盘点明细 */
    private List<StockCheckItemVO> items;
}
