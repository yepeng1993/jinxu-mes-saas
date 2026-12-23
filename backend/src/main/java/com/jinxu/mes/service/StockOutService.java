package com.jinxu.mes.service;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jinxu.mes.assembler.StockOutAssembler;
import com.jinxu.mes.common.exception.BizException;
import com.jinxu.mes.common.exception.NotFoundException;
import com.jinxu.mes.common.exception.ErrorMsg;
import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.dto.StockOutCreateDTO;
import com.jinxu.mes.entity.MaterialDO;
import com.jinxu.mes.entity.StockFlowDO;
import com.jinxu.mes.entity.StockOutDO;
import com.jinxu.mes.entity.StockOutItemDO;
import com.jinxu.mes.enums.FlowActionEnum;
import com.jinxu.mes.enums.FlowBizTypeEnum;
import com.jinxu.mes.mapper.MaterialMapper;
import com.jinxu.mes.mapper.StockFlowMapper;
import com.jinxu.mes.mapper.StockOutItemMapper;
import com.jinxu.mes.mapper.StockOutMapper;
import com.jinxu.mes.tenant.TenantContext;
import com.jinxu.mes.vo.StockOutVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 领料出库服务（ISSUE）
 * ★ 口径：单价的唯一来源 = t_stock.avg_unit_cost（移动加权均价）；出库只减数量，均价不变
 * ★ R2：可用量永远可信，绝不出现负库存（扣减前加行锁校验）
 * ★ R4：任一 t_stock 变动必写 t_stock_flow
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StockOutService {

    private final StockOutMapper stockOutMapper;
    private final StockOutItemMapper stockOutItemMapper;
    private final MaterialMapper materialMapper;
    private final DocNoService docNoService;
    private final StockFlowMapper stockFlowMapper;
    private final JdbcTemplate jdbcTemplate;
    private final StockOutAssembler stockOutAssembler;
    private final RemnantService remnantService;
    private final FlowLogService flowLogService;

    private static final String DOC_TYPE = "STOCK_OUT";
    private static final String BIZ_DOC_TYPE = "STOCK_OUT";
    private static final int PLATE_SCALE = 4;
    private static final BigDecimal ZERO = BigDecimal.ZERO;

    // ==================== 查询 ====================

    public PageResult<StockOutVO> page(long page, long pageSize, String keyword, Integer status) {
        QueryWrapper<StockOutDO> qw = new QueryWrapper<>();
        qw.eq("tenant_id", TenantContext.getTenantId());
        if (keyword != null && !keyword.isBlank()) {
            qw.and(w -> w.like("doc_no", keyword).or().like("ref_order_no", keyword));
        }
        if (status != null) {
            qw.eq("status", status);
        }
        qw.orderByDesc("created_at");
        Page<StockOutDO> p = stockOutMapper.selectPage(Page.of(page, pageSize), qw);
        return PageResult.of(stockOutAssembler.toVOList(p.getRecords()), p.getTotal(), page, pageSize);
    }

    public StockOutVO getById(Long id) {
        StockOutDO so = stockOutMapper.selectById(id);
        if (so == null || !TenantContext.getTenantId().equals(so.getTenantId())) {
            throw new NotFoundException(ErrorMsg.STOCK_OUT_NOT_FOUND);
        }
        return stockOutAssembler.toVO(so, listItems(id));
    }

    /** 查询出库明细（内部使用，返回 DO） */
    public List<StockOutItemDO> listItems(Long stockOutId) {
        return stockOutItemMapper.selectList(new QueryWrapper<StockOutItemDO>()
                .eq("tenant_id", TenantContext.getTenantId())
                .eq("stock_out_id", stockOutId));
    }

    // ==================== 创建领料 ====================

    /**
     * 新建领料出库单（写 t_stock_out + t_stock_out_item，扣减 t_stock 并写 ISSUE 流水）
     *
     * @param dto 出库单请求（含明细）
     */
    @Transactional
    public StockOutVO create(StockOutCreateDTO dto) {
        StockOutDO stockOut = stockOutAssembler.toDO(dto);
        Long tenantId = TenantContext.getTenantId();
        // 幂等：同一请求号已生成出库单则直接返回原单（覆盖离线补传 / 网络重试，避免库存重复扣减）
        Long existedId = findIdByRequestId(tenantId, dto.getRequestId());
        if (existedId != null) {
            log.info("出库幂等命中: requestId={}, docId={}", dto.getRequestId(), existedId);
            return getById(existedId);
        }
        if (stockOut == null || stockOut.getWarehouseId() == null) {
            throw new BizException(ErrorMsg.STOCK_OUT_WAREHOUSE_REQUIRED);
        }
        List<StockOutItemDO> items = stockOutAssembler.toItemDOList(dto.getItems());
        if (items == null || items.isEmpty()) {
            throw new BizException(ErrorMsg.STOCK_OUT_ITEM_EMPTY);
        }

        String docNo = (stockOut.getDocNo() == null || stockOut.getDocNo().isBlank())
                ? docNoService.generate(BIZ_DOC_TYPE, "CK", "t_stock_out") : stockOut.getDocNo();
        String docType = (stockOut.getDocType() == null || stockOut.getDocType().isBlank())
                ? "ISSUE" : stockOut.getDocType();
        LocalDate date = stockOut.getOutDate() == null ? LocalDate.now() : stockOut.getOutDate();
        Long userId = currentUserId();

        // 1. 写头（t_stock_out 采用原生 SQL + RETURNING id，以便同时拿到主键）
        Long stockOutId;
        try {
            stockOutId = jdbcTemplate.queryForObject(
                    "INSERT INTO t_stock_out (tenant_id, doc_no, doc_type, ref_order_no, warehouse_id, out_date, remark, status, created_by, request_id, created_at, updated_at, is_deleted) " +
                            "VALUES (?,?,?,?,?,?,?,?,?,?, now(), now(), FALSE) RETURNING id",
                    Long.class,
                    tenantId, docNo, docType, stockOut.getRefOrderNo(), stockOut.getWarehouseId(),
                    date, stockOut.getRemark(), 2, userId, dto.getRequestId());
        } catch (DuplicateKeyException e) {
            // 唯一索引兜底（uk_stock_out_request）：并发重复提交时返回已生成单据
            Long duplicatedId = findIdByRequestId(tenantId, dto.getRequestId());
            if (duplicatedId != null) {
                return getById(duplicatedId);
            }
            throw e;
        }

        // 2. 逐行：加锁校验 → 扣减库存 → 写明细 → 写流水
        List<StockOutItemDO> savedItems = new ArrayList<>();
        for (StockOutItemDO it : items) {
            if (it.getMaterialId() == null) {
                throw new BizException(ErrorMsg.STOCK_OUT_ITEM_MATERIAL_MISSING);
            }
            MaterialDO m = materialMapper.selectById(it.getMaterialId());
            if (m == null || !tenantId.equals(m.getTenantId())) {
                throw new NotFoundException(ErrorMsg.materialNotFound(it.getMaterialId()));
            }
            if (it.getQuantity() == null || it.getQuantity().compareTo(ZERO) <= 0) {
                throw new BizException(ErrorMsg.issueQtyMustPositive(it.getMaterialId()));
            }

            // 行锁查询（T3 并发：扣减前锁定该 stock 行）
            Map<String, Object> row = findStockForUpdate(tenantId, stockOut.getWarehouseId(),
                    it.getLocationId(), it.getMaterialId(), it.getBatchNo());
            if (row == null) {
                throw new BizException(ErrorMsg.stockInsufficient(it.getMaterialId()));
            }
            BigDecimal oldQty = nvl(asDecimal(row.get("quantity")));
            BigDecimal issueQty = it.getQuantity();
            if (oldQty.compareTo(issueQty) < 0) {
                throw new BizException(ErrorMsg.stockInsufficient(it.getMaterialId(), oldQty, "领用", issueQty));
            }
            Long stockId = ((Number) row.get("id")).longValue();
            BigDecimal avgCost = asDecimal(row.get("avg_unit_cost")); // 单价的唯一来源
            BigDecimal oldTon = asDecimal(row.get("quantity_ton"));
            BigDecimal oldSheet = asDecimal(row.get("quantity_sheet"));

            // 板材：按张换算吨（吨 = 张 / ton_to_sheet）；非板材：吨/张留 NULL
            BigDecimal issueTon = null;
            BigDecimal issueSheet = null;
            if (Boolean.TRUE.equals(m.getIsPlate())) {
                BigDecimal tonToSheet = m.getTonToSheet();
                if (tonToSheet == null || tonToSheet.compareTo(ZERO) <= 0) {
                    throw new BizException(ErrorMsg.missingTonSheetFactor(m.getMaterialCode()));
                }
                issueSheet = issueQty; // quantity = 张数 = quantity_sheet
                issueTon = issueQty.divide(tonToSheet, PLATE_SCALE, RoundingMode.HALF_UP);
            }

            // 扣减数量（均价不变）
            BigDecimal newQty = oldQty.subtract(issueQty);
            jdbcTemplate.update(
                    "UPDATE t_stock SET quantity=?, quantity_ton=?, quantity_sheet=?, last_update_at=now() WHERE id=?",
                    newQty,
                    issueTon == null ? oldTon : subOrNull(oldTon, issueTon),
                    issueSheet == null ? oldSheet : subOrNull(oldSheet, issueSheet),
                    stockId);

            // 明细单价取扣减前该行的移动加权均价
            it.setStockOutId(stockOutId);
            it.setTenantId(tenantId);
            it.setUnitCost(avgCost);
            stockOutItemMapper.insert(it);
            savedItems.add(it);

            // 余料接线：明细带 remnantId 时在事务内标记为已领用（重复领用抛异常→整体回滚）
            if (it.getRemnantId() != null) {
                remnantService.markUsed(it.getRemnantId(), stockOutId);
            }

            // R4：领料必有负流水
            writeFlow(tenantId, stockOut.getWarehouseId(), it.getLocationId(), it.getMaterialId(),
                    it.getBatchNo(), "ISSUE", stockOutId, docNo,
                    issueQty.negate(), negate(issueTon), negate(issueSheet),
                    oldQty, newQty, avgCost);
        }

        log.info("领料单创建: docNo={}, warehouse={}, 明细{}行", docNo, stockOut.getWarehouseId(), savedItems.size());

        StockOutDO saved = stockOutMapper.selectById(stockOutId);
        // 记录领料出库单创建日志（与业务同一事务）
        flowLogService.recordStatus(FlowBizTypeEnum.STOCK_OUT, stockOutId, docNo,
                FlowActionEnum.STOCK_OUT, null, 2);
        return stockOutAssembler.toVO(saved, savedItems);
    }

    // ==================== 作废 ====================

    @Transactional
    public void cancel(Long id) {
        Long tenantId = TenantContext.getTenantId();
        StockOutDO so = stockOutMapper.selectById(id);
        if (so == null || !tenantId.equals(so.getTenantId())) {
            throw new NotFoundException(ErrorMsg.STOCK_OUT_NOT_FOUND);
        }
        if (so.getStatus() == null || so.getStatus() != 2) {
            throw new BizException(ErrorMsg.STOCK_OUT_NOT_CANCELABLE);
        }

        List<StockOutItemDO> items = listItems(id);
        for (StockOutItemDO it : items) {
            cancelOne(tenantId, so, it);
        }

        so.setStatus(1);
        stockOutMapper.updateById(so);
        // 记录作废日志（与业务同一事务）
        flowLogService.recordStatus(FlowBizTypeEnum.STOCK_OUT, so.getId(), so.getDocNo(),
                FlowActionEnum.CANCEL, 2, 1);
        log.info("领料单作废: docNo={}, 回滚明细{}行", so.getDocNo(), items.size());
    }

    /** 作废单行：反向加回库存（均价不变），写 CANCEL_OUT 正流水 */
    private void cancelOne(Long tenantId, StockOutDO so, StockOutItemDO it) {
        Map<String, Object> row = findStockForUpdate(tenantId, so.getWarehouseId(),
                it.getLocationId(), it.getMaterialId(), it.getBatchNo());
        MaterialDO m = materialMapper.selectById(it.getMaterialId());
        BigDecimal addQty = nvl(it.getQuantity());
        BigDecimal addTon = null;
        BigDecimal addSheet = null;
        if (m != null && Boolean.TRUE.equals(m.getIsPlate())) {
            BigDecimal tonToSheet = m.getTonToSheet();
            if (tonToSheet == null || tonToSheet.compareTo(ZERO) <= 0) {
                throw new BizException(ErrorMsg.missingTonSheetFactor(m.getMaterialCode()));
            }
            addSheet = addQty;
            addTon = addQty.divide(tonToSheet, PLATE_SCALE, RoundingMode.HALF_UP);
        }

        if (row == null) {
            // 原领料已把库存扣到 0 并删除？本系统不删行；兜底：新建一条
            jdbcTemplate.update(
                    "INSERT INTO t_stock (tenant_id, warehouse_id, location_id, material_id, batch_no, quantity, quantity_ton, quantity_sheet, avg_unit_cost, last_update_at) " +
                            "VALUES (?,?,?,?,?,?,?,?,?, now())",
                    tenantId, so.getWarehouseId(), it.getLocationId(), it.getMaterialId(), it.getBatchNo(),
                    addQty, addTon, addSheet, it.getUnitCost());
            writeFlow(tenantId, so.getWarehouseId(), it.getLocationId(), it.getMaterialId(),
                    it.getBatchNo(), "CANCEL_OUT", so.getId(), so.getDocNo(),
                    addQty, addTon, addSheet, ZERO, addQty, it.getUnitCost());
            return;
        }
        Long stockId = ((Number) row.get("id")).longValue();
        BigDecimal oldQty = nvl(asDecimal(row.get("quantity")));
        BigDecimal oldTon = asDecimal(row.get("quantity_ton"));
        BigDecimal oldSheet = asDecimal(row.get("quantity_sheet"));
        BigDecimal avgCost = asDecimal(row.get("avg_unit_cost"));
        BigDecimal newQty = oldQty.add(addQty);
        jdbcTemplate.update(
                "UPDATE t_stock SET quantity=?, quantity_ton=?, quantity_sheet=?, last_update_at=now() WHERE id=?",
                newQty,
                addTon == null ? oldTon : addOrNull(oldTon, addTon),
                addSheet == null ? oldSheet : addOrNull(oldSheet, addSheet),
                stockId);
        writeFlow(tenantId, so.getWarehouseId(), it.getLocationId(), it.getMaterialId(),
                it.getBatchNo(), "CANCEL_OUT", so.getId(), so.getDocNo(),
                addQty, addTon, addSheet, oldQty, newQty, avgCost);
    }

    // ==================== t_stock 访问 ====================

    /** 加 FOR UPDATE 行锁查询（并发安全扣减；谓词与 uk_stock 表达式唯一索引一致，避免全表扫描与锁放大） */
    private Map<String, Object> findStockForUpdate(Long tenantId, Long warehouseId, Long locationId,
                                                   Long materialId, String batchNo) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT id, quantity, quantity_ton, quantity_sheet, avg_unit_cost FROM t_stock " +
                        "WHERE tenant_id = ? AND warehouse_id = ? AND material_id = ? " +
                        "AND COALESCE(location_id, 0) = COALESCE(CAST(? AS bigint), 0) " +
                        "AND COALESCE(batch_no, '') = COALESCE(CAST(? AS varchar), '') FOR UPDATE",
                tenantId, warehouseId, materialId, locationId, batchNo);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private void writeFlow(Long tenantId, Long warehouseId, Long locationId, Long materialId, String batchNo,
                           String bizType, Long bizId, String bizNo, BigDecimal quantity, BigDecimal quantityTon,
                           BigDecimal quantitySheet, BigDecimal beforeQty, BigDecimal afterQty, BigDecimal unitCost) {
        StockFlowDO flow = new StockFlowDO();
        flow.setTenantId(tenantId);
        flow.setWarehouseId(warehouseId);
        flow.setLocationId(locationId);
        flow.setMaterialId(materialId);
        flow.setBatchNo(batchNo);
        flow.setBizType(bizType);
        flow.setBizId(bizId);
        flow.setBizNo(bizNo);
        flow.setQuantity(quantity);
        flow.setQuantityTon(quantityTon);
        flow.setQuantitySheet(quantitySheet);
        flow.setBeforeQty(beforeQty);
        flow.setAfterQty(afterQty);
        flow.setUnitCost(unitCost);
        flow.setOperatorId(currentUserId());
        stockFlowMapper.insert(flow);
    }

    // ==================== 工具 ====================

    private Long currentUserId() {
        try {
            return StpUtil.getLoginIdAsLong();
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 按客户端请求号查询已生成的出库单主键（幂等键）
     *
     * @param tenantId  租户
     * @param requestId 客户端请求号，空值不参与幂等
     * @return 单据主键；不存在返回 null
     */
    private Long findIdByRequestId(Long tenantId, String requestId) {
        if (requestId == null || requestId.isBlank()) {
            return null;
        }
        List<Long> ids = jdbcTemplate.queryForList(
                "SELECT id FROM t_stock_out WHERE tenant_id = ? AND request_id = ? AND is_deleted = false LIMIT 1",
                Long.class, tenantId, requestId);
        return ids.isEmpty() ? null : ids.get(0);
    }

    private static BigDecimal nvl(BigDecimal v) {
        return v == null ? ZERO : v;
    }

    private static BigDecimal asDecimal(Object o) {
        if (o == null) return null;
        if (o instanceof BigDecimal bd) return bd;
        return new BigDecimal(o.toString());
    }

    private static BigDecimal addOrNull(BigDecimal a, BigDecimal b) {
        if (a == null && b == null) return null;
        return nvl(a).add(nvl(b));
    }

    private static BigDecimal subOrNull(BigDecimal a, BigDecimal b) {
        if (a == null && b == null) return null;
        return nvl(a).subtract(nvl(b));
    }

    private static BigDecimal negate(BigDecimal v) {
        return v == null ? null : v.negate();
    }
}
