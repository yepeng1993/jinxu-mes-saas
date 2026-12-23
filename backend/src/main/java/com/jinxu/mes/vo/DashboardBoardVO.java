package com.jinxu.mes.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 首页 / 大屏看板聚合 VO
 * <p>覆盖三类指标：生产执行、库存、质量。前端按固定周期轮询本接口。</p>
 */
@Data
public class DashboardBoardVO {

    // ===== 生产执行 =====
    /** 生产中工单数 */
    private Long inProgressOrderCount;

    /** 待派工 / 待处理任务数 */
    private Long pendingTaskCount;

    /** 进行中派工任务数 */
    private Long processingTaskCount;

    /** 工单状态分布 */
    private List<NameValueVO> orderStatusDist;

    /** 派工任务状态分布 */
    private List<NameValueVO> taskStatusDist;

    /** 近 30 天完工产量趋势 */
    private List<DailyPointVO> outputTrend;

    // ===== 库存 =====
    /** 库存总量 */
    private BigDecimal stockTotalQty;

    /** 近 30 天出入库趋势 */
    private List<StockTrendPointVO> stockTrend;

    // ===== 质量 =====
    /** 质检合格率（百分比，保留 2 位） */
    private BigDecimal qcPassRate;

    /** 质检合格数量 */
    private BigDecimal qcPassQty;

    /** 质检不良数量 */
    private BigDecimal qcDefectQty;

    /** 不良原因 TOP 排行 */
    private List<NameValueVO> defectTop;

    /** 数据更新时间 */
    private LocalDateTime updatedAt;
}
