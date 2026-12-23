package com.jinxu.mes.vo;

import lombok.Data;

import java.math.BigDecimal;

/** 首页「最近工单」行 VO */
@Data
public class RecentOrderVO {
    private Long id;
    private String orderNo;
    private String productName;
    private Integer status;
    private BigDecimal plannedQty;
    private BigDecimal completedQty;
    private String statusText;
}
