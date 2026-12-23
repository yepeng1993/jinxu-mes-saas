package com.jinxu.mes.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.jinxu.mes.assembler.OrderCostAssembler;
import com.jinxu.mes.common.exception.BizException;
import com.jinxu.mes.common.exception.NotFoundException;
import com.jinxu.mes.common.exception.ErrorMsg;
import com.jinxu.mes.entity.*;
import com.jinxu.mes.mapper.*;
import com.jinxu.mes.tenant.TenantContext;
import com.jinxu.mes.vo.OrderCostBreakdownVO;
import com.jinxu.mes.vo.OrderCostExcelVO;
import com.jinxu.mes.vo.OrderCostVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * ★ 工单成本归集服务（核心差异化）
 * 负责一张工单的真实毛利核算：
 *
 * 总成本 = 直接材料 + 外协加工费（分摊后） + 直接人工（报工×工序单价） + 制造费用分摊
 * 毛利    = 工单收入（来自销售订单） - 总成本
 * 毛利率  = 毛利 / 收入 × 100%
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderCostService {

    private final OrderCostMapper orderCostMapper;
    private final ProductionOrderMapper orderMapper;
    private final OutsourcingFeeAllocationMapper allocationMapper;
    private final JdbcTemplate jdbcTemplate;
    private final OrderCostAssembler orderCostAssembler;

    /**
     * ★ 重新计算工单成本（毛利报表用）
     * 聚合各成本维度 + 从销售订单折算收入
     */
    @Transactional
    public OrderCostVO calcAndSave(Long orderId) {
        Long tenantId = TenantContext.getTenantId();

        // 1. 工单存在性
        ProductionOrderDO order = orderMapper.selectById(orderId);
        if (order == null) throw new NotFoundException(ErrorMsg.ORDER_NOT_FOUND);

        // 2. 直接材料成本 = 领料金额 - 余料回冲
        BigDecimal materialCost = nvl(sumMaterialCost(orderId));

        // 3. 外协加工费 = 费用分摊汇总
        BigDecimal outsourceCost = sumOutsourceCost(orderId);

        // 4. 直接人工 = 报工数量 × 工序单价 汇总
        BigDecimal laborCost = sumLaborCost(orderId);

        // 5. 制造费用分摊
        BigDecimal overhead = sumOverhead(orderId);

        BigDecimal totalCost = materialCost.add(outsourceCost).add(laborCost).add(overhead);

        // 6. 收入 = 关联销售订单明细金额 × (工单完工数量 / 销售数量)
        BigDecimal revenue = nvl(calcRevenue(order));

        // 7. 毛利 & 毛利率
        BigDecimal grossProfit = revenue.subtract(totalCost);
        BigDecimal grossProfitRate = BigDecimal.ZERO;
        if (revenue.compareTo(BigDecimal.ZERO) > 0) {
            grossProfitRate = grossProfit.divide(revenue, 4, RoundingMode.HALF_UP);
        }

        // 8. upsert
        OrderCostDO oc = orderCostMapper.selectOne(
                new QueryWrapper<OrderCostDO>().eq("tenant_id", tenantId).eq("order_id", orderId));
        if (oc == null) {
            oc = new OrderCostDO();
            oc.setTenantId(tenantId);
            oc.setOrderId(orderId);
            oc.setMaterialCost(materialCost);
            oc.setOutsourceCost(outsourceCost);
            oc.setLaborCost(laborCost);
            oc.setMfgOverhead(overhead);
            oc.setTotalCost(totalCost);
            oc.setRevenue(revenue);
            oc.setGrossProfit(grossProfit);
            oc.setGrossProfitRate(grossProfitRate);
            oc.setCalcTime(LocalDateTime.now());
            orderCostMapper.insert(oc);
        } else {
            oc.setMaterialCost(materialCost);
            oc.setOutsourceCost(outsourceCost);
            oc.setLaborCost(laborCost);
            oc.setMfgOverhead(overhead);
            oc.setTotalCost(totalCost);
            oc.setRevenue(revenue);
            oc.setGrossProfit(grossProfit);
            oc.setGrossProfitRate(grossProfitRate);
            oc.setCalcTime(LocalDateTime.now());
            orderCostMapper.updateById(oc);
        }

        log.info("工单成本核算完成: order={}, 材料={}, 外协={}, 人工={}, 制造={}, 总成本={}, 毛利={}",
                order.getOrderNo(), materialCost, outsourceCost, laborCost, overhead, totalCost, grossProfit);
        return orderCostAssembler.toVO(oc);
    }

    /**
     * 批量重算（重新生成全部工单成本）
     */
    @Transactional
    public int recalcAll() {
        Long tenantId = TenantContext.getTenantId();
        List<ProductionOrderDO> orders = orderMapper.selectList(
                new QueryWrapper<ProductionOrderDO>().eq("tenant_id", tenantId));
        int count = 0;
        for (ProductionOrderDO o : orders) {
            try {
                calcAndSave(o.getId());
                count++;
            } catch (Exception e) {
                log.warn("重算工单 {} 成本失败: {}", o.getOrderNo(), e.getMessage());
            }
        }
        return count;
    }

    /**
     * ★ 毛利报表查询（按工单，支持产品/状态/时间/关键字筛选）
     */
    public List<OrderCostVO> grossProfitReport(Long productId, Integer status,
                                             LocalDateTime startDate, LocalDateTime endDate,
                                             String keyword) {
        Long tenantId = TenantContext.getTenantId();
        // 模糊匹配模式在 Java 侧拼好：stringtype=unspecified 下 SQL 内 CONCAT('%', ?, '%') 无法推断参数类型
        String keywordLike = (keyword == null || keyword.isBlank()) ? null : "%" + keyword.trim() + "%";
        List<OrderCostDO> costs = orderCostMapper.selectGrossProfitReport(
                tenantId, productId, status, startDate, endDate, keywordLike);
        if (costs.isEmpty()) {
            return new ArrayList<>();
        }
        // orderNo / productName 已改为 VO 字段，DO 为纯表映射故在此批量补齐
        List<Long> orderIds = costs.stream()
                .map(OrderCostDO::getOrderId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        Map<Long, ProductionOrderDO> orderMap = new HashMap<>();
        if (!orderIds.isEmpty()) {
            orderMap = orderMapper.selectBatchIds(orderIds).stream()
                    .collect(Collectors.toMap(ProductionOrderDO::getId, o -> o, (a, b) -> a));
        }
        List<OrderCostVO> result = new ArrayList<>(costs.size());
        for (OrderCostDO oc : costs) {
            OrderCostVO vo = orderCostAssembler.toVO(oc);
            ProductionOrderDO po = orderMap.get(oc.getOrderId());
            if (po != null) {
                vo.setOrderNo(po.getOrderNo());
                vo.setProductName(po.getProductNameSnapshot());
            }
            result.add(vo);
        }
        return result;
    }

    /**
     * ★ 工单毛利报表导出数据装配
     * <p>直接复用 {@link #grossProfitReport} 的查询结果，保证「导出 == 页面报表」（R3 红线），
     * 不另起一套 SQL；租户隔离同样由 grossProfitReport 内部的 {@code tenant_id} 条件兜底
     * （导出接口免走框架级租户拦截时，这里是唯一的二次校验点）。</p>
     */
    public List<OrderCostExcelVO> exportGrossProfit(Long productId, Integer status,
                                                    LocalDateTime startDate, LocalDateTime endDate,
                                                    String keyword) {
        return grossProfitReport(productId, status, startDate, endDate, keyword).stream()
                .map(OrderCostService::toExcelVO)
                .collect(Collectors.toList());
    }

    /** 报表 VO → 导出 VO（毛利率换算为百分数，其余字段原样透传） */
    private static OrderCostExcelVO toExcelVO(OrderCostVO vo) {
        OrderCostExcelVO e = new OrderCostExcelVO();
        e.setOrderNo(vo.getOrderNo());
        e.setProductName(vo.getProductName());
        e.setRevenue(vo.getRevenue());
        e.setMaterialCost(vo.getMaterialCost());
        e.setOutsourceCost(vo.getOutsourceCost());
        e.setLaborCost(vo.getLaborCost());
        e.setMfgOverhead(vo.getMfgOverhead());
        e.setTotalCost(vo.getTotalCost());
        e.setGrossProfit(vo.getGrossProfit());
        BigDecimal rate = vo.getGrossProfitRate();
        e.setGrossProfitRate(rate == null ? null
                : rate.multiply(BigDecimal.valueOf(100)).setScale(2, RoundingMode.HALF_UP));
        return e;
    }

    /**
     * ★ 工单毛利下钻（R3 红线：毛利必须能下钻到明细）
     * 返回四个成本维度的逐条明细 + 顶部汇总
     */
    public OrderCostBreakdownVO breakdown(Long orderId) {
        Long tenantId = TenantContext.getTenantId();

        // 顶部汇总：t_order_cost LEFT JOIN t_production_order
        List<Map<String, Object>> head = jdbcTemplate.queryForList(
                "SELECT po.id AS \"orderId\", po.order_no AS \"orderNo\", " +
                        "po.product_name_snapshot AS \"productName\", " +
                        "COALESCE(oc.material_cost,0) AS \"materialCost\", " +
                        "COALESCE(oc.outsource_cost,0) AS \"outsourceCost\", " +
                        "COALESCE(oc.labor_cost,0) AS \"laborCost\", " +
                        "COALESCE(oc.mfg_overhead,0) AS \"mfgOverhead\", " +
                        "COALESCE(oc.total_cost,0) AS \"totalCost\", " +
                        "COALESCE(oc.revenue,0) AS \"revenue\", " +
                        "COALESCE(oc.gross_profit,0) AS \"grossProfit\", " +
                        "COALESCE(oc.gross_profit_rate,0) AS \"grossProfitRate\" " +
                        "FROM t_production_order po " +
                        "LEFT JOIN t_order_cost oc ON oc.order_id = po.id AND oc.tenant_id = po.tenant_id " +
                        "WHERE po.id = ? AND po.tenant_id = ? AND po.is_deleted = FALSE",
                orderId, tenantId);
        if (head.isEmpty()) throw new NotFoundException(ErrorMsg.ORDER_NOT_FOUND);

        // 顶部汇总行 → VO（JSON key 与原 Map key 保持一致）
        Map<String, Object> headRow = head.get(0);
        OrderCostBreakdownVO vo = new OrderCostBreakdownVO();
        vo.setOrderId(((Number) headRow.get("orderId")).longValue());
        vo.setOrderNo((String) headRow.get("orderNo"));
        vo.setProductName((String) headRow.get("productName"));
        vo.setMaterialCost(toDecimal(headRow.get("materialCost")));
        vo.setOutsourceCost(toDecimal(headRow.get("outsourceCost")));
        vo.setLaborCost(toDecimal(headRow.get("laborCost")));
        vo.setMfgOverhead(toDecimal(headRow.get("mfgOverhead")));
        vo.setTotalCost(toDecimal(headRow.get("totalCost")));
        vo.setRevenue(toDecimal(headRow.get("revenue")));
        vo.setGrossProfit(toDecimal(headRow.get("grossProfit")));
        vo.setGrossProfitRate(toDecimal(headRow.get("grossProfitRate")));

        // 1) 直接材料明细 = 实际领料（正数）+ 余料回冲（负数），合计应等于汇总 materialCost
        List<Map<String, Object>> materialList = jdbcTemplate.queryForList(
                "SELECT '领料' AS type, o.doc_no AS source, m.material_name AS name, m.spec AS spec, " +
                        "i.quantity AS quantity, m.unit AS unit, " +
                        "(i.quantity * COALESCE(i.unit_cost,0)) AS amount " +
                        "FROM t_stock_out o " +
                        "JOIN t_stock_out_item i ON i.stock_out_id = o.id " +
                        "JOIN t_material m ON m.id = i.material_id " +
                        "WHERE o.tenant_id = ? AND o.is_deleted = FALSE AND i.is_deleted = FALSE " +
                        "AND o.ref_order_no = (SELECT order_no FROM t_production_order WHERE id = ?) " +
                        "ORDER BY o.doc_no, i.id",
                tenantId, orderId);
        // 余料回冲 = 本工单下料产生的可用余料价值（重量÷1000 × 母板吨价），以负数行冲减材料成本
        materialList.addAll(jdbcTemplate.queryForList(
                "SELECT '余料回冲' AS type, r.remnant_no AS source, m.material_name AS name, " +
                        "m.spec AS spec, r.weight_kg AS quantity, 'kg' AS unit, " +
                        "(-(r.weight_kg / " + MaterialDO.KG_PER_TON.toPlainString() + " * COALESCE(m.unit_price,0))) AS amount " +
                        "FROM t_remnant r JOIN t_material m ON m.id = r.material_id " +
                        "WHERE r.tenant_id = ? AND r.is_deleted = FALSE AND m.is_deleted = FALSE " +
                        "AND r.source_order_id = ? AND r.status = 1 " +
                        "ORDER BY r.remnant_no",
                tenantId, orderId));
        vo.setMaterialList(materialList);

        // 2) 外协分摊明细
        List<Map<String, Object>> outsourceList = jdbcTemplate.queryForList(
                "SELECT f.fee_no AS \"feeNo\", s.supplier_name AS \"supplierName\", " +
                        "a.ratio AS ratio, a.amount AS amount " +
                        "FROM t_outsourcing_fee_allocation a " +
                        "JOIN t_outsourcing_fee f ON f.id = a.fee_id AND f.is_deleted = FALSE " +
                        "LEFT JOIN t_supplier s ON s.id = f.supplier_id AND s.is_deleted = FALSE " +
                        "WHERE a.tenant_id = ? AND a.order_id = ? " +
                        "ORDER BY f.fee_no",
                tenantId, orderId);
        vo.setOutsourceList(outsourceList);

        // 3) 报工明细（直接人工 = 报工数量 × 工序单价）
        List<Map<String, Object>> laborList = jdbcTemplate.queryForList(
                "SELECT r.report_time AS \"reportTime\", t.process_name_snapshot AS \"processName\", " +
                        "r.finish_qty AS \"finishQty\", COALESCE(p.unit_price,0) AS \"unitPrice\", " +
                        "r.finish_qty * COALESCE(p.unit_price,0) AS amount " +
                        "FROM t_order_report r " +
                        "LEFT JOIN t_order_task t ON t.id = r.task_id AND t.is_deleted = FALSE " +
                        "LEFT JOIN t_process p ON p.id = t.process_id AND p.is_deleted = FALSE " +
                        "WHERE r.tenant_id = ? AND r.order_id = ? AND r.is_deleted = FALSE " +
                        "ORDER BY r.report_time",
                tenantId, orderId);
        vo.setLaborList(laborList);

        // 4) 制造费用分摊明细
        List<Map<String, Object>> overheadList = jdbcTemplate.queryForList(
                "SELECT o.period AS period, o.category AS category, " +
                        "a.basis_value AS \"basisValue\", a.ratio AS ratio, a.amount AS amount " +
                        "FROM t_mfg_overhead_alloc a " +
                        "JOIN t_mfg_overhead o ON o.id = a.overhead_id AND o.is_deleted = FALSE " +
                        "WHERE a.tenant_id = ? AND a.order_id = ? " +
                        "ORDER BY o.period, o.category",
                tenantId, orderId);
        vo.setOverheadList(overheadList);

        return vo;
    }

    /** 列值（BigDecimal/Number）→ BigDecimal */
    private static BigDecimal toDecimal(Object value) {
        if (value == null) {
            return null;
        }
        return value instanceof BigDecimal ? (BigDecimal) value : new BigDecimal(value.toString());
    }

    // ========= 私有：各成本维度 =========

    private BigDecimal sumMaterialCost(Long orderId) {
        // 直接材料 = 实际领料金额 - 余料回冲金额
        //   领料：t_stock_out_item × unit_cost，按 ref_order_no = 工单号 关联
        //   余料回冲：本工单下料产生的可用余料价值 = 重量(kg)÷1000 × 母板吨价(unit_price)
        Long tenantId = TenantContext.getTenantId();
        try {
            BigDecimal out = jdbcTemplate.queryForObject(
                    "SELECT COALESCE(SUM(i.quantity * i.unit_cost),0) " +
                            "FROM t_stock_out o JOIN t_stock_out_item i ON o.id = i.stock_out_id " +
                            "WHERE o.tenant_id = ? AND o.is_deleted = FALSE AND i.is_deleted = FALSE " +
                            "AND o.ref_order_no = (SELECT order_no FROM t_production_order WHERE id = ?)",
                    BigDecimal.class, tenantId, orderId);
            BigDecimal rebate = jdbcTemplate.queryForObject(
                    "SELECT COALESCE(SUM(r.weight_kg / " + MaterialDO.KG_PER_TON.toPlainString() + " * COALESCE(m.unit_price,0)),0) " +
                            "FROM t_remnant r JOIN t_material m ON m.id = r.material_id " +
                            "WHERE r.tenant_id = ? AND r.is_deleted = FALSE AND m.is_deleted = FALSE " +
                            "AND r.source_order_id = ? AND r.status = 1",
                    BigDecimal.class, tenantId, orderId);
            return (out != null ? out : BigDecimal.ZERO)
                    .subtract(rebate != null ? rebate : BigDecimal.ZERO);
        } catch (Exception e) {
            log.warn("sumMaterialCost 计算失败，返回 null 由调用方兜底: orderId={}", orderId, e);
            return null;
        }
    }

    private BigDecimal sumOutsourceCost(Long orderId) {
        BigDecimal val = jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(amount),0) FROM t_outsourcing_fee_allocation " +
                        "WHERE tenant_id = ? AND order_id = ?",
                BigDecimal.class, TenantContext.getTenantId(), orderId);
        return val != null ? val : BigDecimal.ZERO;
    }

    private BigDecimal sumLaborCost(Long orderId) {
        // 报工 → 派工任务 → 工序单价（不能直接用 task_id 关联 t_process）
        BigDecimal val = jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(r.finish_qty * COALESCE(p.unit_price,0)),0) " +
                        "FROM t_order_report r " +
                        "LEFT JOIN t_order_task t ON t.id = r.task_id AND t.is_deleted = FALSE " +
                        "LEFT JOIN t_process p ON p.id = t.process_id AND p.is_deleted = FALSE " +
                        "WHERE r.tenant_id = ? AND r.order_id = ? AND r.is_deleted = FALSE",
                BigDecimal.class, TenantContext.getTenantId(), orderId);
        return val != null ? val : BigDecimal.ZERO;
    }

    private BigDecimal sumOverhead(Long orderId) {
        BigDecimal val = jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(amount),0) FROM t_mfg_overhead_alloc " +
                        "WHERE tenant_id = ? AND order_id = ?",
                BigDecimal.class, TenantContext.getTenantId(), orderId);
        return val != null ? val : BigDecimal.ZERO;
    }

    /**
     * 工单收入 = 关联销售订单明细金额 × (工单完工数量 / 销售数量)
     * 按产品匹配（同产品多订单项累加）
     */
    private BigDecimal calcRevenue(ProductionOrderDO order) {
        if (order.getSalesOrderId() == null) {
            return BigDecimal.ZERO; // 没关联销售订单则不计收入
        }
        try {
            // 原生 SQL 不经多租户插件，显式带 tenant_id 防止跨租户读取销售订单明细金额
            BigDecimal val = jdbcTemplate.queryForObject(
                    "SELECT COALESCE(SUM(si.amount * LEAST(?, si.quantity) / NULLIF(si.quantity, 0)), 0) " +
                            "FROM t_sales_order_item si " +
                            "WHERE si.order_id = ? AND si.material_id = ? AND si.tenant_id = ?",
                    BigDecimal.class, nvl(order.getFinishedQty()), order.getSalesOrderId(),
                    order.getProductId(), TenantContext.getTenantId());
            return val != null ? val : BigDecimal.ZERO;
        } catch (Exception e) {
            log.warn("calcRevenue 计算失败，返回 null 由调用方兜底: orderId={}", order.getId(), e);
            return null;
        }
    }

    /** null → 0（成本/收入子查询失败时兜底，失败已由 WARN 日志告警，不再静默） */
    private static BigDecimal nvl(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }
}
