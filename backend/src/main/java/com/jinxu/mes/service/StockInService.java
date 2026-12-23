package com.jinxu.mes.service;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jinxu.mes.assembler.StockInAssembler;
import com.jinxu.mes.common.exception.BizException;
import com.jinxu.mes.common.exception.NotFoundException;
import com.jinxu.mes.common.exception.ErrorMsg;
import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.dto.StockInCreateDTO;
import com.jinxu.mes.entity.MaterialDO;
import com.jinxu.mes.entity.StockFlowDO;
import com.jinxu.mes.entity.StockInDO;
import com.jinxu.mes.entity.StockInItemDO;
import com.jinxu.mes.enums.FlowActionEnum;
import com.jinxu.mes.enums.FlowBizTypeEnum;
import com.jinxu.mes.mapper.MaterialMapper;
import com.jinxu.mes.mapper.StockFlowMapper;
import com.jinxu.mes.mapper.StockInItemMapper;
import com.jinxu.mes.mapper.StockInMapper;
import com.jinxu.mes.tenant.TenantContext;
import com.jinxu.mes.vo.StockInVO;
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
 * 入库单服务（板材按吨/按张入库，自动换算并汇总到 t_stock）
 * ★ 板材口径：quantity = 张数（基本单位），quantity_sheet = 张数，quantity_ton = 吨，unit_cost = 元/张
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StockInService {

    private final StockInMapper stockInMapper;
    private final StockInItemMapper stockInItemMapper;
    private final MaterialMapper materialMapper;
    private final DocNoService docNoService;
    private final StockFlowMapper stockFlowMapper;
    private final JdbcTemplate jdbcTemplate;
    private final StockInAssembler stockInAssembler;
    private final FlowLogService flowLogService;

    private static final String DOC_TYPE = "STOCK_IN";
    private static final int PLATE_SCALE = 4;
    private static final BigDecimal ZERO = BigDecimal.ZERO;

    // ==================== 查询 ====================

    public PageResult<StockInVO> page(long page, long pageSize, String docType, String keyword) {
        QueryWrapper<StockInDO> qw = new QueryWrapper<>();
        qw.eq("tenant_id", TenantContext.getTenantId());
        if (docType != null && !docType.isBlank()) {
            qw.eq("doc_type", docType);
        }
        if (keyword != null && !keyword.isBlank()) {
            qw.and(w -> w.like("doc_no", keyword).or().like("ref_order_no", keyword));
        }
        qw.orderByDesc("created_at");
        Page<StockInDO> p = stockInMapper.selectPage(Page.of(page, pageSize), qw);
        return PageResult.of(stockInAssembler.toVOList(p.getRecords()), p.getTotal(), page, pageSize);
    }

    public StockInVO getById(Long id) {
        StockInDO si = stockInMapper.selectById(id);
        if (si == null || !TenantContext.getTenantId().equals(si.getTenantId())) {
            throw new NotFoundException(ErrorMsg.STOCK_IN_NOT_FOUND);
        }
        return stockInAssembler.toVO(si, listItems(id));
    }

    /** 查询入库明细（内部使用，返回 DO） */
    public List<StockInItemDO> listItems(Long stockInId) {
        return stockInItemMapper.selectList(new QueryWrapper<StockInItemDO>()
                .eq("tenant_id", TenantContext.getTenantId())
                .eq("stock_in_id", stockInId));
    }

    // ==================== 创建入库 ====================

    /**
     * 新建入库单（写入 t_stock_in + t_stock_in_item，并 upsert t_stock）
     *
     * @param dto 入库单请求（含明细）
     */
    @Transactional
    public StockInVO create(StockInCreateDTO dto) {
        StockInDO stockIn = stockInAssembler.toDO(dto);
        Long tenantId = TenantContext.getTenantId();
        // 幂等：同一请求号已生成入库单则直接返回原单（覆盖离线补传 / 网络重试，避免库存重复增加）
        Long existedId = findIdByRequestId(tenantId, dto.getRequestId());
        if (existedId != null) {
            log.info("入库幂等命中: requestId={}, docId={}", dto.getRequestId(), existedId);
            return getById(existedId);
        }
        if (stockIn == null || stockIn.getWarehouseId() == null) {
            throw new BizException(ErrorMsg.STOCK_IN_WAREHOUSE_REQUIRED);
        }
        List<StockInItemDO> items = stockInAssembler.toItemDOList(dto.getItems());
        if (items == null || items.isEmpty()) {
            throw new BizException(ErrorMsg.STOCK_IN_ITEM_EMPTY);
        }

        String docNo = (stockIn.getDocNo() == null || stockIn.getDocNo().isBlank())
                ? docNoService.generate(DOC_TYPE, "RK", "t_stock_in") : stockIn.getDocNo();
        String docType = (stockIn.getDocType() == null || stockIn.getDocType().isBlank())
                ? "PURCHASE" : stockIn.getDocType();
        LocalDate date = stockIn.getInDate() == null ? LocalDate.now() : stockIn.getInDate();
        Long userId = currentUserId();
        // 退料入库（docType=RETURN）流水写 RETURN，其余入库统一写 STOCK_IN
        String bizType = flowBizType(docType);

        // 1. 写头（t_stock_in 采用原生 SQL + RETURNING id，以便同时拿到主键）
        Long stockInId;
        try {
            stockInId = jdbcTemplate.queryForObject(
                    "INSERT INTO t_stock_in (tenant_id, doc_no, doc_type, ref_order_no, warehouse_id, in_date, remark, status, created_by, request_id, created_at, updated_at, is_deleted) " +
                            "VALUES (?,?,?,?,?,?,?,?,?,?, now(), now(), FALSE) RETURNING id",
                    Long.class,
                    tenantId, docNo, docType, stockIn.getRefOrderNo(), stockIn.getWarehouseId(),
                    date, stockIn.getRemark(), 2, userId, dto.getRequestId());
        } catch (DuplicateKeyException e) {
            // 唯一索引兜底（uk_stock_in_request）：并发重复提交时返回已生成单据
            Long duplicatedId = findIdByRequestId(tenantId, dto.getRequestId());
            if (duplicatedId != null) {
                return getById(duplicatedId);
            }
            throw e;
        }

        // 2. 逐行换算 + 写明细 + upsert 库存
        List<StockInItemDO> savedItems = new ArrayList<>();
        for (StockInItemDO it : items) {
            if (it.getMaterialId() == null) {
                throw new BizException(ErrorMsg.STOCK_IN_ITEM_MATERIAL_MISSING);
            }
            MaterialDO m = materialMapper.selectById(it.getMaterialId());
            if (m == null || !tenantId.equals(m.getTenantId())) {
                throw new NotFoundException(ErrorMsg.materialNotFound(it.getMaterialId()));
            }
            if (Boolean.TRUE.equals(m.getIsPlate())) {
                fillPlateQuantity(m, it);
            } else {
                fillNormalQuantity(it);
            }
            // 数量必须为正（换算后校验，保证基本单位数量 > 0）
            if (it.getQuantity() == null || it.getQuantity().compareTo(ZERO) <= 0) {
                throw new BizException(ErrorMsg.QTY_MUST_POSITIVE);
            }

            it.setStockInId(stockInId);
            it.setTenantId(tenantId);
            stockInItemMapper.insert(it);
            savedItems.add(it);

            increaseStock(tenantId, docNo, stockInId, stockIn.getWarehouseId(), it.getLocationId(),
                    it.getMaterialId(), it.getBatchNo(), it.getQuantity(), it.getQuantityTon(),
                    it.getQuantitySheet(), it.getUnitCost(), bizType);
        }

        log.info("入库单创建: docNo={}, warehouse={}, 明细{}行", docNo, stockIn.getWarehouseId(), savedItems.size());

        StockInDO saved = stockInMapper.selectById(stockInId);
        // 记录入库单创建日志（与业务同一事务）
        flowLogService.recordStatus(FlowBizTypeEnum.STOCK_IN, stockInId, docNo,
                FlowActionEnum.STOCK_IN, null, 2);
        // 回填主键/审计字段，便于前端展示
        return stockInAssembler.toVO(saved, savedItems);
    }

    // ==================== 作废 ====================

    @Transactional
    public void cancel(Long id) {
        Long tenantId = TenantContext.getTenantId();
        StockInDO si = stockInMapper.selectById(id);
        if (si == null || !tenantId.equals(si.getTenantId())) {
            throw new NotFoundException(ErrorMsg.STOCK_IN_NOT_FOUND);
        }
        if (si.getStatus() == null || si.getStatus() != 2) {
            throw new BizException(ErrorMsg.STOCK_IN_NOT_CANCELABLE);
        }

        List<StockInItemDO> items = listItems(id);
        // 反向扣减库存（不足则抛异常，事务回滚）
        for (StockInItemDO it : items) {
            decreaseStock(tenantId, si.getDocNo(), si.getId(), si.getWarehouseId(), it.getLocationId(),
                    it.getMaterialId(), it.getBatchNo(), it.getQuantity(), it.getQuantityTon(),
                    it.getQuantitySheet());
        }

        si.setStatus(1);
        stockInMapper.updateById(si);
        // 记录作废日志（与业务同一事务）
        flowLogService.recordStatus(FlowBizTypeEnum.STOCK_IN, si.getId(), si.getDocNo(),
                FlowActionEnum.CANCEL, 2, 1);
        log.info("入库单作废: docNo={}, 回滚明细{}行", si.getDocNo(), items.size());
    }

    // ==================== 板材/普通 换算 ====================

    /**
     * 板材换算：tonToSheet 已由 MaterialService 算好，此处只做吨↔张的换算与回填
     * quantity = quantity_sheet = 张数；quantity_ton = 吨；unit_cost 视为元/张
     */
    private void fillPlateQuantity(MaterialDO m, StockInItemDO it) {
        BigDecimal tonToSheet = m.getTonToSheet();
        if (tonToSheet == null || tonToSheet.compareTo(ZERO) <= 0) {
            throw new BizException(ErrorMsg.missingTonSheetFactor(m.getMaterialCode()));
        }
        BigDecimal sheets = it.getQuantitySheet();
        BigDecimal tons = it.getQuantityTon();
        BigDecimal qty = it.getQuantity();

        // 只给基本单位数量时，视为张数
        if (sheets == null && qty != null) {
            sheets = qty;
        }
        // 缺哪边补哪边
        if (tons == null && sheets != null) {
            tons = sheets.divide(tonToSheet, PLATE_SCALE, RoundingMode.HALF_UP);
        } else if (sheets == null && tons != null) {
            sheets = tons.multiply(tonToSheet).setScale(PLATE_SCALE, RoundingMode.HALF_UP);
        }
        if (sheets == null) sheets = ZERO;
        if (tons == null) tons = ZERO;

        it.setQuantitySheet(sheets);
        it.setQuantity(sheets);
        it.setQuantityTon(tons);
    }

    private void fillNormalQuantity(StockInItemDO it) {
        if (it.getQuantity() == null) {
            it.setQuantity(ZERO);
        }
        it.setQuantityTon(null);
        it.setQuantitySheet(null);
    }

    // ==================== t_stock upsert ====================

    /**
     * 入库累加：统一的原子 upsert（存在则累加数量并重算移动加权平均成本，不存在则新增）
     * 冲突目标 = 表达式唯一索引 uk_stock (tenant_id, warehouse_id, material_id,
     * COALESCE(location_id, 0), COALESCE(batch_no, ''))，二并发首建同一库存行时不再撞 23505
     */
    private void increaseStock(Long tenantId, String docNo, Long stockInId, Long warehouseId, Long locationId,
                               Long materialId, String batchNo, BigDecimal qty, BigDecimal qtyTon,
                               BigDecimal qtySheet, BigDecimal unitCost, String bizType) {
        // 先加行锁读旧量（不存在视为 0）：仅用于流水 before/after 快照
        Map<String, Object> row = findStockForUpdate(tenantId, warehouseId, locationId, materialId, batchNo);
        BigDecimal oldQty = row == null ? ZERO : nvl(asDecimal(row.get("quantity")));
        BigDecimal addQty = nvl(qty);
        BigDecimal cost = nvl(unitCost);

        // 统一原子 upsert（PG 的 DO UPDATE 中 SET 表达式引用的 t_stock.quantity 为更新前旧值，移动加权平均语义正确）
        Map<String, Object> updated = jdbcTemplate.queryForMap(
                "INSERT INTO t_stock (tenant_id, warehouse_id, location_id, material_id, batch_no, quantity, quantity_ton, quantity_sheet, avg_unit_cost, last_update_at) " +
                        "VALUES (?,?,?,?,?,?,?,?,?, now()) " +
                        "ON CONFLICT (tenant_id, warehouse_id, material_id, COALESCE(location_id, 0), COALESCE(batch_no, '')) DO UPDATE SET " +
                        "quantity = t_stock.quantity + EXCLUDED.quantity, " +
                        "quantity_ton = COALESCE(t_stock.quantity_ton,0) + COALESCE(EXCLUDED.quantity_ton,0), " +
                        "quantity_sheet = COALESCE(t_stock.quantity_sheet,0) + COALESCE(EXCLUDED.quantity_sheet,0), " +
                        "avg_unit_cost = CASE WHEN (t_stock.quantity + EXCLUDED.quantity) > 0 " +
                        "THEN (t_stock.quantity * COALESCE(t_stock.avg_unit_cost,0) + EXCLUDED.quantity * COALESCE(EXCLUDED.avg_unit_cost,0)) / (t_stock.quantity + EXCLUDED.quantity) " +
                        "ELSE COALESCE(t_stock.avg_unit_cost, EXCLUDED.avg_unit_cost) END, " +
                        "last_update_at = now() " +
                        "RETURNING id, quantity, avg_unit_cost",
                tenantId, warehouseId, locationId, materialId, batchNo,
                addQty, qtyTon, qtySheet, cost);
        BigDecimal newQty = nvl(asDecimal(updated.get("quantity")));
        // R4：入库必有流水（新增行 before=0、after=本次入库量）
        writeFlow(tenantId, warehouseId, locationId, materialId, batchNo, bizType,
                stockInId, docNo, addQty, qtyTon, qtySheet, oldQty, newQty, cost);
    }

    /**
     * 作废扣减：数量不足抛异常；均价保持不变
     */
    private void decreaseStock(Long tenantId, String docNo, Long stockInId, Long warehouseId, Long locationId,
                               Long materialId, String batchNo, BigDecimal qty, BigDecimal qtyTon,
                               BigDecimal qtySheet) {
        Map<String, Object> row = findStockForUpdate(tenantId, warehouseId, locationId, materialId, batchNo);
        if (row == null) {
            throw new BizException(ErrorMsg.stockInCancelNoStock(materialId));
        }
        Long stockId = ((Number) row.get("id")).longValue();
        BigDecimal oldQty = nvl(asDecimal(row.get("quantity")));
        BigDecimal subQty = nvl(qty);
        if (oldQty.compareTo(subQty) < 0) {
            throw new BizException(ErrorMsg.stockInCancelInsufficient(materialId, oldQty, subQty));
        }
        BigDecimal oldTon = asDecimal(row.get("quantity_ton"));
        BigDecimal oldSheet = asDecimal(row.get("quantity_sheet"));
        BigDecimal oldAvg = nvl(asDecimal(row.get("avg_unit_cost")));
        jdbcTemplate.update(
                "UPDATE t_stock SET quantity=?, quantity_ton=?, quantity_sheet=?, last_update_at=now() WHERE id=?",
                oldQty.subtract(subQty), subOrNull(oldTon, qtyTon), subOrNull(oldSheet, qtySheet), stockId);
        // R4：作废入库必有反向流水（带符号为负，均价不变）
        writeFlow(tenantId, warehouseId, locationId, materialId, batchNo, "CANCEL_IN",
                stockInId, docNo, subQty.negate(), negate(qtyTon), negate(qtySheet),
                oldQty, oldQty.subtract(subQty), oldAvg);
    }

    /**
     * 写库存流水（R4 红线）
     */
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

    /** 加 FOR UPDATE 行锁查询（谓词与 uk_stock 表达式唯一索引一致，避免全表扫描与锁放大） */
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

    // ==================== 工具 ====================

    /**
     * 入库单据类型 → 库存流水 biz_type 映射：
     * 退料入库（RETURN）写 RETURN，其余（PURCHASE/FINISHED/REMNANT/OUTSOURCE）统一写 STOCK_IN
     */
    private static String flowBizType(String docType) {
        return "RETURN".equalsIgnoreCase(docType) ? "RETURN" : "STOCK_IN";
    }

    private Long currentUserId() {
        try {
            return StpUtil.getLoginIdAsLong();
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 按客户端请求号查询已生成的入库单主键（幂等键）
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
                "SELECT id FROM t_stock_in WHERE tenant_id = ? AND request_id = ? AND is_deleted = false LIMIT 1",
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

    private static BigDecimal subOrNull(BigDecimal a, BigDecimal b) {
        if (a == null && b == null) return null;
        return nvl(a).subtract(nvl(b));
    }

    private static BigDecimal negate(BigDecimal v) {
        return v == null ? null : v.negate();
    }
}
