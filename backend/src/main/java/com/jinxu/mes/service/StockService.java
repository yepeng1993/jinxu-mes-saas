package com.jinxu.mes.service;

import com.jinxu.mes.assembler.StockAssembler;
import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.tenant.TenantContext;
import com.jinxu.mes.vo.StockAvailableVO;
import com.jinxu.mes.vo.StockVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 实时库存服务（t_stock 为实时汇总表，可用量直接取 quantity / quantity_ton / quantity_sheet）
 * 板材：quantity = 张数，quantity_sheet = 张数，quantity_ton = 吨，avg_unit_cost = 元/张
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StockService {

    private final JdbcTemplate jdbcTemplate;
    private final StockAssembler stockAssembler;

    private static final String SELECT_COLS =
            "SELECT s.id AS \"id\", s.warehouse_id AS \"warehouseId\", s.location_id AS \"locationId\", " +
                    "s.material_id AS \"materialId\", s.batch_no AS \"batchNo\", " +
                    "s.quantity AS \"quantity\", s.quantity_ton AS \"quantityTon\", s.quantity_sheet AS \"quantitySheet\", " +
                    "s.avg_unit_cost AS \"avgUnitCost\", s.last_update_at AS \"lastUpdateAt\", " +
                    "m.material_code AS \"materialCode\", m.material_name AS \"materialName\", m.spec AS \"spec\", " +
                    "m.unit AS \"unit\", m.is_plate AS \"isPlate\", m.sheet_weight AS \"sheetWeight\", m.ton_to_sheet AS \"tonToSheet\", " +
                    "w.warehouse_name AS \"warehouseName\" ";

    private static final String FROM_JOIN =
            " FROM t_stock s " +
                    " JOIN t_material m ON m.id = s.material_id AND m.is_deleted = FALSE " +
                    " JOIN t_warehouse w ON w.id = s.warehouse_id AND w.is_deleted = FALSE ";

    /**
     * 分页查询实时库存（联查物料/仓库）
     */
    public PageResult<StockVO> page(long page, long pageSize, Long materialId,
                                                Long warehouseId, String keyword) {
        Long tenantId = TenantContext.getTenantId();
        StringBuilder where = new StringBuilder(" WHERE s.tenant_id = ? ");
        List<Object> args = new ArrayList<>();
        args.add(tenantId);
        if (materialId != null) {
            where.append(" AND s.material_id = ? ");
            args.add(materialId);
        }
        if (warehouseId != null) {
            where.append(" AND s.warehouse_id = ? ");
            args.add(warehouseId);
        }
        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND (m.material_code LIKE ? OR m.material_name LIKE ?) ");
            String kw = "%" + keyword + "%";
            args.add(kw);
            args.add(kw);
        }

        Long total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) " + FROM_JOIN + where, Long.class, args.toArray());

        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(pageSize);
        pageArgs.add(Math.max(0, (page - 1) * pageSize));
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                SELECT_COLS + FROM_JOIN + where + " ORDER BY s.last_update_at DESC LIMIT ? OFFSET ?",
                pageArgs.toArray());

        return PageResult.of(stockAssembler.toVOList(rows), total == null ? 0 : total, page, pageSize);
    }

    /**
     * 单个物料在指定仓库的可用量（跨批次/库位汇总）；查不到返回 0 值对象，不抛异常
     */
    public StockAvailableVO available(Long materialId, Long warehouseId) {
        Long tenantId = TenantContext.getTenantId();
        StringBuilder sql = new StringBuilder(
                "SELECT COALESCE(SUM(s.quantity),0) AS \"quantity\", " +
                        "COALESCE(SUM(s.quantity_ton),0) AS \"quantityTon\", " +
                        "COALESCE(SUM(s.quantity_sheet),0) AS \"quantitySheet\", " +
                        "COALESCE(SUM(s.quantity * s.avg_unit_cost),0) AS \"amount\", " +
                        "m.material_code AS \"materialCode\", m.material_name AS \"materialName\", " +
                        "m.unit AS \"unit\", m.is_plate AS \"isPlate\", " +
                        "m.sheet_weight AS \"sheetWeight\", m.ton_to_sheet AS \"tonToSheet\" " +
                        "FROM t_material m " +
                        "LEFT JOIN t_stock s ON s.material_id = m.id AND s.tenant_id = m.tenant_id ");
        List<Object> args = new ArrayList<>();
        if (warehouseId != null) {
            sql.append(" AND s.warehouse_id = ? ");
            args.add(warehouseId);
        }
        sql.append(" WHERE m.id = ? AND m.tenant_id = ? AND m.is_deleted = FALSE ");
        args.add(materialId);
        args.add(tenantId);
        sql.append(" GROUP BY m.id, m.material_code, m.material_name, m.unit, m.is_plate, m.sheet_weight, m.ton_to_sheet ");

        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql.toString(), args.toArray());
        if (rows.isEmpty()) {
            // 物料不存在时的 0 值对象
            return stockAssembler.toZeroAvailableVO(materialId, warehouseId);
        }
        StockAvailableVO vo = stockAssembler.toAvailableVO(rows.get(0));
        vo.setMaterialId(materialId);
        vo.setWarehouseId(warehouseId);
        return vo;
    }
}
