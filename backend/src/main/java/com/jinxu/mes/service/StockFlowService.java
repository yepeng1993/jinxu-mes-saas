package com.jinxu.mes.service;

import com.jinxu.mes.assembler.StockFlowAssembler;
import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.tenant.TenantContext;
import com.jinxu.mes.vo.ReconcileVO;
import com.jinxu.mes.vo.StockFlowVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 库存流水服务（t_stock_flow）
 * ★ R4 对平口径：按 (warehouse_id, location_id, material_id, batch_no) 分组的
 *   SUM(t_stock_flow.quantity) 必须 = t_stock.quantity
 * 注意：t_stock 无 is_deleted；t_stock_flow 有 is_deleted
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StockFlowService {

    private final JdbcTemplate jdbcTemplate;
    private final StockFlowAssembler stockFlowAssembler;

    private static final String SELECT_COLS =
            "SELECT id AS \"id\", created_at AS \"createdAt\", warehouse_id AS \"warehouseId\", " +
                    "location_id AS \"locationId\", material_id AS \"materialId\", batch_no AS \"batchNo\", " +
                    "biz_type AS \"bizType\", biz_id AS \"bizId\", biz_no AS \"bizNo\", " +
                    "quantity AS \"quantity\", quantity_ton AS \"quantityTon\", quantity_sheet AS \"quantitySheet\", " +
                    "before_qty AS \"beforeQty\", after_qty AS \"afterQty\", unit_cost AS \"unitCost\", " +
                    "operator_id AS \"operatorId\", remark AS \"remark\" ";

    public PageResult<StockFlowVO> page(long page, long pageSize, Long materialId, Long warehouseId) {
        Long tenantId = TenantContext.getTenantId();
        StringBuilder where = new StringBuilder(" WHERE tenant_id = ? AND is_deleted = FALSE ");
        List<Object> args = new ArrayList<>();
        args.add(tenantId);
        if (materialId != null) {
            where.append(" AND material_id = ? ");
            args.add(materialId);
        }
        if (warehouseId != null) {
            where.append(" AND warehouse_id = ? ");
            args.add(warehouseId);
        }

        Long total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM t_stock_flow " + where, Long.class, args.toArray());

        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(pageSize);
        pageArgs.add(Math.max(0, (page - 1) * pageSize));
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                SELECT_COLS + " FROM t_stock_flow " + where + " ORDER BY created_at DESC, id DESC LIMIT ? OFFSET ?",
                pageArgs.toArray());

        return PageResult.of(stockFlowAssembler.toVOList(rows), total == null ? 0 : total, page, pageSize);
    }

    /**
     * 对平校验：t_stock.quantity 之和 与 t_stock_flow.quantity 之和 的比对
     * diff = stockQty − flowSum；balanced = diff == 0
     */
    public ReconcileVO reconcile(Long materialId, Long warehouseId) {
        Long tenantId = TenantContext.getTenantId();

        StringBuilder stockWhere = new StringBuilder(" WHERE tenant_id = ? ");
        List<Object> stockArgs = new ArrayList<>();
        stockArgs.add(tenantId);
        if (materialId != null) {
            stockWhere.append(" AND material_id = ? ");
            stockArgs.add(materialId);
        }
        if (warehouseId != null) {
            stockWhere.append(" AND warehouse_id = ? ");
            stockArgs.add(warehouseId);
        }
        BigDecimal stockQty = jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(quantity),0) FROM t_stock " + stockWhere,
                BigDecimal.class, stockArgs.toArray());

        StringBuilder flowWhere = new StringBuilder(" WHERE tenant_id = ? AND is_deleted = FALSE ");
        List<Object> flowArgs = new ArrayList<>();
        flowArgs.add(tenantId);
        if (materialId != null) {
            flowWhere.append(" AND material_id = ? ");
            flowArgs.add(materialId);
        }
        if (warehouseId != null) {
            flowWhere.append(" AND warehouse_id = ? ");
            flowArgs.add(warehouseId);
        }
        BigDecimal flowSum = jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(quantity),0) FROM t_stock_flow " + flowWhere,
                BigDecimal.class, flowArgs.toArray());

        BigDecimal s = stockQty == null ? BigDecimal.ZERO : stockQty;
        BigDecimal f = flowSum == null ? BigDecimal.ZERO : flowSum;
        BigDecimal diff = s.subtract(f);

        return stockFlowAssembler.toReconcileVO(materialId, warehouseId, s, f, diff);
    }
}
