package com.jinxu.mes.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/** 首页概览统计 VO */
@Data
public class DashboardSummaryVO {

    /** 工单总数 */
    private Long orderTotal;

    /** 生产中工单数 */
    private Long orderInProgress;

    /** 已完工工单数 */
    private Long orderCompleted;

    /** 物料数 */
    private Long materialCount;

    /** 库存总量 */
    private BigDecimal stockTotalQty;

    /** 本月入库量 */
    private BigDecimal monthInQty;

    /** 本月出库量 */
    private BigDecimal monthOutQty;

    /** 待派工 / 待处理任务数 */
    private Long pendingTaskCount;

    /** 最近 10 条工单 */
    private List<RecentOrderVO> recentOrders;
}
