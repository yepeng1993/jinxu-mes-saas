package com.jinxu.mes.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jinxu.mes.common.exception.ErrorMsg;
import com.jinxu.mes.entity.MaterialDO;
import com.jinxu.mes.entity.OrderReportDO;
import com.jinxu.mes.entity.OrderTaskDO;
import com.jinxu.mes.entity.ProductionOrderDO;
import com.jinxu.mes.entity.QCOrderDO;
import com.jinxu.mes.entity.StockDO;
import com.jinxu.mes.entity.StockFlowDO;
import com.jinxu.mes.mapper.DefectRecordMapper;
import com.jinxu.mes.mapper.MaterialMapper;
import com.jinxu.mes.mapper.OrderReportMapper;
import com.jinxu.mes.mapper.OrderTaskMapper;
import com.jinxu.mes.mapper.ProductionOrderMapper;
import com.jinxu.mes.mapper.QCOrderMapper;
import com.jinxu.mes.mapper.StockFlowMapper;
import com.jinxu.mes.mapper.StockMapper;
import com.jinxu.mes.tenant.TenantContext;
import com.jinxu.mes.vo.DailyPointVO;
import com.jinxu.mes.vo.DashboardBoardVO;
import com.jinxu.mes.vo.DashboardSummaryVO;
import com.jinxu.mes.vo.NameValueVO;
import com.jinxu.mes.vo.RecentOrderVO;
import com.jinxu.mes.vo.StockTrendPointVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;

/**
 * 首页概览 / 看板服务（全部按当前租户统计，禁止 SELECT *）
 */
@Service
@RequiredArgsConstructor
public class DashboardService {

    /** 工单状态：生产中 */
    private static final int ORDER_STATUS_PROCESSING = 2;
    /** 工单状态：完工 */
    private static final int ORDER_STATUS_DONE = 5;
    /** 派工任务状态：进行中 */
    private static final int TASK_STATUS_PROCESSING = 2;
    /** 派工任务状态：完成 */
    private static final int TASK_STATUS_DONE = 4;
    /** 最近工单条数 */
    private static final int RECENT_ORDER_LIMIT = 10;
    /** 看板趋势统计天数 */
    private static final int BOARD_TREND_DAYS = 30;
    /** 不良原因 TOP 条数 */
    private static final int DEFECT_TOP_LIMIT = 8;
    /** 入库流水业务类型 */
    private static final String BIZ_TYPE_STOCK_IN = "STOCK_IN";
    /** 领料流水业务类型 */
    private static final String BIZ_TYPE_ISSUE = "ISSUE";
    /** 日期展示格式 */
    private static final DateTimeFormatter DAY_FMT = DateTimeFormatter.ofPattern("MM-dd");

    private final ProductionOrderMapper productionOrderMapper;
    private final MaterialMapper materialMapper;
    private final StockMapper stockMapper;
    private final StockFlowMapper stockFlowMapper;
    private final OrderTaskMapper orderTaskMapper;
    private final OrderReportMapper orderReportMapper;
    private final QCOrderMapper qcOrderMapper;
    private final DefectRecordMapper defectRecordMapper;

    public DashboardSummaryVO summary() {
        Long tenantId = TenantContext.getTenantId();
        DashboardSummaryVO vo = new DashboardSummaryVO();

        vo.setOrderTotal(productionOrderMapper.selectCount(
                new QueryWrapper<ProductionOrderDO>().eq("tenant_id", tenantId)));
        vo.setOrderInProgress(productionOrderMapper.selectCount(
                new QueryWrapper<ProductionOrderDO>().eq("tenant_id", tenantId).eq("status", ORDER_STATUS_PROCESSING)));
        vo.setOrderCompleted(productionOrderMapper.selectCount(
                new QueryWrapper<ProductionOrderDO>().eq("tenant_id", tenantId).eq("status", ORDER_STATUS_DONE)));
        vo.setMaterialCount(materialMapper.selectCount(
                new QueryWrapper<MaterialDO>().eq("tenant_id", tenantId)));

        vo.setStockTotalQty(sumColumn(stockMapper.selectMaps(
                new QueryWrapper<StockDO>().select("COALESCE(SUM(quantity),0) AS total").eq("tenant_id", tenantId))));

        LocalDateTime monthStart = LocalDate.now().withDayOfMonth(1).atStartOfDay();
        vo.setMonthInQty(sumColumn(stockFlowMapper.selectMaps(new QueryWrapper<StockFlowDO>()
                .select("COALESCE(SUM(quantity),0) AS total")
                .eq("tenant_id", tenantId)
                .eq("biz_type", BIZ_TYPE_STOCK_IN)
                .ge("created_at", monthStart))));
        vo.setMonthOutQty(sumColumn(stockFlowMapper.selectMaps(new QueryWrapper<StockFlowDO>()
                .select("COALESCE(ABS(SUM(quantity)),0) AS total")
                .eq("tenant_id", tenantId)
                .eq("biz_type", BIZ_TYPE_ISSUE)
                .ge("created_at", monthStart))));

        vo.setPendingTaskCount(orderTaskMapper.selectCount(new QueryWrapper<OrderTaskDO>()
                .eq("tenant_id", tenantId)
                .lt("status", TASK_STATUS_DONE)));

        vo.setRecentOrders(recentOrders(tenantId));
        return vo;
    }

    /**
     * 看板聚合数据：生产执行 + 库存 + 质量
     */
    public DashboardBoardVO board() {
        Long tenantId = TenantContext.getTenantId();
        DashboardBoardVO vo = new DashboardBoardVO();

        // ---- 生产执行 ----
        vo.setInProgressOrderCount(productionOrderMapper.selectCount(new QueryWrapper<ProductionOrderDO>()
                .eq("tenant_id", tenantId).eq("status", ORDER_STATUS_PROCESSING)));
        vo.setPendingTaskCount(orderTaskMapper.selectCount(new QueryWrapper<OrderTaskDO>()
                .eq("tenant_id", tenantId).lt("status", TASK_STATUS_DONE)));
        vo.setProcessingTaskCount(orderTaskMapper.selectCount(new QueryWrapper<OrderTaskDO>()
                .eq("tenant_id", tenantId).eq("status", TASK_STATUS_PROCESSING)));
        vo.setOrderStatusDist(distribution(
                productionOrderMapper.selectMaps(new QueryWrapper<ProductionOrderDO>()
                        .select("status AS s", "COUNT(*) AS c")
                        .eq("tenant_id", tenantId)
                        .groupBy("status")),
                "s", "c", ErrorMsg::orderStatusName));
        vo.setTaskStatusDist(distribution(
                orderTaskMapper.selectMaps(new QueryWrapper<OrderTaskDO>()
                        .select("status AS s", "COUNT(*) AS c")
                        .eq("tenant_id", tenantId)
                        .groupBy("status")),
                "s", "c", ErrorMsg::taskStatusName));
        vo.setOutputTrend(outputTrend(tenantId));

        // ---- 库存 ----
        vo.setStockTotalQty(sumColumn(stockMapper.selectMaps(
                new QueryWrapper<StockDO>().select("COALESCE(SUM(quantity),0) AS total").eq("tenant_id", tenantId))));
        vo.setStockTrend(stockTrend(tenantId));

        // ---- 质量 ----
        fillQuality(tenantId, vo);

        vo.setUpdatedAt(LocalDateTime.now());
        return vo;
    }

    /** 最近 10 条工单（id 倒序） */
    private List<RecentOrderVO> recentOrders(Long tenantId) {
        QueryWrapper<ProductionOrderDO> qw = new QueryWrapper<>();
        qw.eq("tenant_id", tenantId).orderByDesc("id");
        Page<ProductionOrderDO> p = productionOrderMapper.selectPage(Page.of(1, RECENT_ORDER_LIMIT), qw);
        return p.getRecords().stream().map(o -> {
            RecentOrderVO r = new RecentOrderVO();
            r.setId(o.getId());
            r.setOrderNo(o.getOrderNo());
            r.setProductName(o.getProductNameSnapshot());
            r.setStatus(o.getStatus());
            r.setPlannedQty(o.getPlanQuantity());
            r.setCompletedQty(o.getFinishedQty());
            r.setStatusText(ErrorMsg.orderStatusName(o.getStatus()));
            return r;
        }).toList();
    }

    /** 状态分布：把 group by 结果转成「文案-数量」列表 */
    private List<NameValueVO> distribution(List<Map<String, Object>> rows, String codeKey, String valueKey,
                                           Function<Integer, String> namer) {
        List<NameValueVO> list = new ArrayList<>();
        if (rows == null) {
            return list;
        }
        for (Map<String, Object> row : rows) {
            Integer code = toInt(row.get(codeKey));
            String name = code == null ? "未知" : namer.apply(code);
            list.add(new NameValueVO(name, toDecimal(row.get(valueKey))));
        }
        return list;
    }

    /** 近 30 天完工产量趋势（按日报工 finish_qty 汇总） */
    private List<DailyPointVO> outputTrend(Long tenantId) {
        LocalDateTime since = LocalDate.now().minusDays(BOARD_TREND_DAYS - 1L).atStartOfDay();
        List<Map<String, Object>> rows = orderReportMapper.selectMaps(new QueryWrapper<OrderReportDO>()
                .select("DATE(report_time) AS d", "COALESCE(SUM(finish_qty),0) AS v")
                .eq("tenant_id", tenantId)
                .ge("report_time", since)
                .groupBy("DATE(report_time)"));
        Map<LocalDate, BigDecimal> acc = new TreeMap<>();
        for (Map<String, Object> row : rows) {
            LocalDate day = toLocalDate(row.get("d"));
            if (day == null) {
                continue;
            }
            acc.merge(day, toDecimal(row.get("v")), BigDecimal::add);
        }
        List<DailyPointVO> list = new ArrayList<>(acc.size());
        acc.forEach((day, value) -> {
            DailyPointVO p = new DailyPointVO();
            p.setDate(day.format(DAY_FMT));
            p.setValue(value);
            list.add(p);
        });
        return list;
    }

    /** 近 30 天出入库趋势（按日汇总 STOCK_IN / ISSUE 流水） */
    private List<StockTrendPointVO> stockTrend(Long tenantId) {
        LocalDateTime since = LocalDate.now().minusDays(BOARD_TREND_DAYS - 1L).atStartOfDay();
        List<Map<String, Object>> rows = stockFlowMapper.selectMaps(new QueryWrapper<StockFlowDO>()
                .select("DATE(created_at) AS d",
                        "COALESCE(SUM(CASE WHEN biz_type = '" + BIZ_TYPE_STOCK_IN + "' THEN quantity END),0) AS in_qty",
                        "COALESCE(SUM(CASE WHEN biz_type = '" + BIZ_TYPE_ISSUE + "' THEN -quantity END),0) AS out_qty")
                .eq("tenant_id", tenantId)
                .ge("created_at", since)
                .groupBy("DATE(created_at)"));
        Map<LocalDate, StockTrendPointVO> acc = new TreeMap<>();
        for (Map<String, Object> row : rows) {
            LocalDate day = toLocalDate(row.get("d"));
            if (day == null) {
                continue;
            }
            StockTrendPointVO p = acc.computeIfAbsent(day, k -> {
                StockTrendPointVO np = new StockTrendPointVO();
                np.setDate(k.format(DAY_FMT));
                np.setInQty(BigDecimal.ZERO);
                np.setOutQty(BigDecimal.ZERO);
                return np;
            });
            p.setInQty(p.getInQty().add(toDecimal(row.get("in_qty"))));
            p.setOutQty(p.getOutQty().add(toDecimal(row.get("out_qty"))));
        }
        return new ArrayList<>(acc.values());
    }

    /** 质量：合格率、合格/不良数量、不良原因 TOP */
    private void fillQuality(Long tenantId, DashboardBoardVO vo) {
        List<Map<String, Object>> rows = qcOrderMapper.selectMaps(new QueryWrapper<QCOrderDO>()
                .select("COALESCE(SUM(pass_qty),0) AS pass", "COALESCE(SUM(defect_qty),0) AS defect")
                .eq("tenant_id", tenantId));
        BigDecimal pass = BigDecimal.ZERO;
        BigDecimal defect = BigDecimal.ZERO;
        if (rows != null && !rows.isEmpty()) {
            pass = toDecimal(rows.get(0).get("pass"));
            defect = toDecimal(rows.get(0).get("defect"));
        }
        vo.setQcPassQty(pass);
        vo.setQcDefectQty(defect);
        BigDecimal total = pass.add(defect);
        vo.setQcPassRate(total.compareTo(BigDecimal.ZERO) > 0
                ? pass.multiply(BigDecimal.valueOf(100)).divide(total, 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO);

        List<Map<String, Object>> top = defectRecordMapper.selectDefectTop(tenantId, DEFECT_TOP_LIMIT);
        List<NameValueVO> topList = new ArrayList<>();
        if (top != null) {
            for (Map<String, Object> row : top) {
                topList.add(new NameValueVO(String.valueOf(row.get("name")), toDecimal(row.get("value"))));
            }
        }
        vo.setDefectTop(topList);
    }

    /** 取聚合查询的首行首列为 BigDecimal（无结果时返回 0） */
    private BigDecimal sumColumn(List<Map<String, Object>> rows) {
        if (rows == null || rows.isEmpty()) {
            return BigDecimal.ZERO;
        }
        Object value = rows.get(0).values().iterator().next();
        if (value == null) {
            return BigDecimal.ZERO;
        }
        return value instanceof BigDecimal bd ? bd : new BigDecimal(value.toString());
    }

    private Integer toInt(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number n) {
            return n.intValue();
        }
        try {
            return Integer.valueOf(value.toString());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private BigDecimal toDecimal(Object value) {
        if (value == null) {
            return BigDecimal.ZERO;
        }
        if (value instanceof BigDecimal bd) {
            return bd;
        }
        if (value instanceof Number n) {
            return new BigDecimal(n.toString());
        }
        try {
            return new BigDecimal(value.toString());
        } catch (NumberFormatException e) {
            return BigDecimal.ZERO;
        }
    }

    private LocalDate toLocalDate(Object value) {
        if (value instanceof java.sql.Date d) {
            return d.toLocalDate();
        }
        if (value instanceof LocalDate ld) {
            return ld;
        }
        if (value instanceof java.sql.Timestamp ts) {
            return ts.toLocalDateTime().toLocalDate();
        }
        if (value instanceof LocalDateTime ldt) {
            return ldt.toLocalDate();
        }
        if (value == null) {
            return null;
        }
        try {
            return LocalDate.parse(value.toString().substring(0, 10));
        } catch (RuntimeException e) {
            return null;
        }
    }
}
