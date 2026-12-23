package com.jinxu.mes.vo;

import lombok.Data;

import java.math.BigDecimal;

/** 按日出入库趋势点（双值） */
@Data
public class StockTrendPointVO {

    /** 日期（MM-dd） */
    private String date;

    /** 入库量 */
    private BigDecimal inQty;

    /** 出库量 */
    private BigDecimal outQty;
}
