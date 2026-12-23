package com.jinxu.mes.service;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jinxu.mes.assembler.OutsourcingReturnAssembler;
import com.jinxu.mes.common.exception.BizException;
import com.jinxu.mes.common.exception.NotFoundException;
import com.jinxu.mes.common.exception.ErrorMsg;
import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.dto.OutsourcingReturnCreateDTO;
import com.jinxu.mes.entity.MaterialDO;
import com.jinxu.mes.entity.OutsourcingReturnDO;
import com.jinxu.mes.entity.OutsourcingReturnItemDO;
import com.jinxu.mes.entity.StockFlowDO;
import com.jinxu.mes.enums.FlowActionEnum;
import com.jinxu.mes.enums.FlowBizTypeEnum;
import com.jinxu.mes.mapper.MaterialMapper;
import com.jinxu.mes.mapper.OutsourcingReturnItemMapper;
import com.jinxu.mes.mapper.OutsourcingReturnMapper;
import com.jinxu.mes.mapper.StockFlowMapper;
import com.jinxu.mes.tenant.TenantContext;
import com.jinxu.mes.vo.OutsourcingLossVO;
import com.jinxu.mes.vo.OutsourcingReturnVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 外协回料服务（OS_RECEIVE：加回库存、写正流水）
 * ★ R1：均价不变（回料不加权）
 * ★ R2：查询 t_stock 加 FOR UPDATE
 * ★ R4：任一 t_stock 变动必写 t_stock_flow，after − before == quantity
 * ★ 超回校验：已回料总数 + 本次 ≤ 发料数量
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OutsourcingReturnService {

    private final OutsourcingReturnMapper returnMapper;
    private final OutsourcingReturnItemMapper returnItemMapper;
    private final MaterialMapper materialMapper;
    private final DocNoService docNoService;
    private final StockFlowMapper stockFlowMapper;
    private final JdbcTemplate jdbcTemplate;
    private final OutsourcingReturnAssembler assembler;
    private final FlowLogService flowLogService;

    private static final String DOC_TYPE = "OS_RETURN";
    private static final int PLATE_SCALE = 4;
    private static final BigDecimal ZERO = BigDecimal.ZERO;

    // ==================== 查询 ====================

    public PageResult<OutsourcingReturnVO> page(long page, long pageSize, String keyword,
                                              Long orderId, Long supplierId, Integer status) {
        Long tenantId = TenantContext.getTenantId();
        QueryWrapper<OutsourcingReturnDO> qw = new QueryWrapper<>();
        qw.eq("tenant_id", tenantId);
        if (keyword != null && !keyword.isBlank()) {
            qw.like("doc_no", keyword);
        }
        if (orderId != null) qw.eq("order_id", orderId);
        if (supplierId != null) qw.eq("supplier_id", supplierId);
        if (status != null) qw.eq("status", status);
        qw.orderByDesc("created_at");
        Page<OutsourcingReturnDO> p = returnMapper.selectPage(Page.of(page, pageSize), qw);
        List<OutsourcingReturnVO> vos = assembler.toVOList(p.getRecords());
        fillNames(tenantId, vos);
        for (OutsourcingReturnVO vo : vos) {
            assembler.setLossQty(vo, lossByIssue(tenantId, vo.getIssueId()));
        }
        return PageResult.of(vos, p.getTotal(), page, pageSize);
    }

    public OutsourcingReturnVO getById(Long id) {
        Long tenantId = TenantContext.getTenantId();
        OutsourcingReturnDO ret = returnMapper.selectById(id);
        if (ret == null || !tenantId.equals(ret.getTenantId())) {
            throw new NotFoundException(ErrorMsg.OUTSOURCING_RETURN_NOT_FOUND);
        }
        OutsourcingReturnVO vo = assembler.toVO(ret);
        assembler.fillItems(vo, returnItemMapper.selectList(new QueryWrapper<OutsourcingReturnItemDO>()
                .eq("return_id", id)));
        fillNames(tenantId, List.of(vo));
        assembler.setLossQty(vo, lossByIssue(tenantId, vo.getIssueId()));
        return vo;
    }

    /**
     * 损耗查询：损耗 = 该工单发料数量 − 该工单已回料数量（仅计算，不落库）
     */
    public OutsourcingLossVO loss(Long orderId) {
        Long tenantId = TenantContext.getTenantId();
        BigDecimal issueQty = nvl(jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(i.quantity),0) FROM t_outsourcing_issue_item i " +
                        "JOIN t_outsourcing_issue h ON h.id = i.issue_id " +
                        "WHERE h.tenant_id = ? AND h.order_id = ? AND h.is_deleted = FALSE",
                BigDecimal.class, tenantId, orderId));
        BigDecimal returnQty = nvl(jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(ri.quantity),0) FROM t_outsourcing_return_item ri " +
                        "JOIN t_outsourcing_return r ON r.id = ri.return_id " +
                        "WHERE r.tenant_id = ? AND r.order_id = ? AND r.status = 2 AND r.is_deleted = FALSE",
                BigDecimal.class, tenantId, orderId));
        OutsourcingLossVO vo = new OutsourcingLossVO();
        vo.setOrderId(orderId);
        vo.setIssueQty(issueQty);
        vo.setReturnQty(returnQty);
        vo.setLossQty(issueQty.subtract(returnQty));
        return vo;
    }

    /** 某发料单（issue）的损耗 = 发料数量 − 已回料数量 */
    private BigDecimal lossByIssue(Long tenantId, Long issueId) {
        if (issueId == null) return null;
        // issueId 可能来自客户端入参，且 JdbcTemplate 原生 SQL 不经多租户插件，
        // 故必须显式带上 tenant_id，否则可读出他租户发料单的数量
        BigDecimal issueQty = nvl(jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(quantity),0) FROM t_outsourcing_issue_item WHERE issue_id = ? AND tenant_id = ?",
                BigDecimal.class, issueId, tenantId));
        BigDecimal returnQty = nvl(jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(ri.quantity),0) FROM t_outsourcing_return_item ri " +
                        "JOIN t_outsourcing_return r ON r.id = ri.return_id " +
                        "WHERE r.tenant_id = ? AND r.issue_id = ? AND r.status = 2 AND r.is_deleted = FALSE",
                BigDecimal.class, tenantId, issueId));
        return issueQty.subtract(returnQty);
    }

    // ==================== 创建回料 ====================

    /**
     * 新建外协回料单：超回校验 + 写头/明细 + 加回库存 + 写 OS_RECEIVE 正流水
     */
    @Transactional
    public OutsourcingReturnVO create(OutsourcingReturnCreateDTO dto) {
        Long tenantId = TenantContext.getTenantId();
        if (dto == null || dto.getOrderId() == null) {
            throw new BizException(ErrorMsg.OUTSOURCING_ORDER_REQUIRED);
        }
        if (dto.getSupplierId() == null) {
            throw new BizException(ErrorMsg.OUTSOURCING_SUPPLIER_REQUIRED);
        }
        OutsourcingReturnDO ret = assembler.toDO(dto);
        List<OutsourcingReturnItemDO> items = assembler.toItemDOList(dto.getItems());
        if (items == null || items.isEmpty()) {
            throw new BizException(ErrorMsg.OUTSOURCING_RETURN_ITEM_EMPTY);
        }
        Long issueId = ret.getIssueId();

        String docNo = (ret.getDocNo() == null || ret.getDocNo().isBlank())
                ? docNoService.generate(DOC_TYPE, "HL", "t_outsourcing_return") : ret.getDocNo();
        LocalDate date = ret.getReturnDate() != null ? ret.getReturnDate() : LocalDate.now();
        String rmk = ret.getRemark();

        BigDecimal totalQty = ZERO;
        for (OutsourcingReturnItemDO it : items) {
            if (it.getQuantity() == null || it.getQuantity().compareTo(ZERO) <= 0) {
                throw new BizException(ErrorMsg.OUTSOURCING_RETURN_QTY_POSITIVE);
            }
            totalQty = totalQty.add(it.getQuantity());
        }

        // 超回校验（issue_id 为空则跳过）
        if (issueId != null) {
            for (OutsourcingReturnItemDO it : items) {
                checkOverReturn(tenantId, issueId, it.getMaterialId(), it.getQuantity());
            }
        }

        // 1. 写头
        Long returnId = jdbcTemplate.queryForObject(
                "INSERT INTO t_outsourcing_return (tenant_id, doc_no, issue_id, order_id, supplier_id, return_date, total_qty, remark, status, created_at, updated_at, is_deleted) " +
                        "VALUES (?,?,?,?,?,?,?,?,?, now(), now(), FALSE) RETURNING id",
                Long.class,
                tenantId, docNo, issueId, ret.getOrderId(), ret.getSupplierId(), date, totalQty, rmk, 2);

        // 2. 逐行：写明细 + 加回库存 + 写流水
        for (OutsourcingReturnItemDO it : items) {
            if (it.getMaterialId() == null) {
                throw new BizException(ErrorMsg.OUTSOURCING_RETURN_ITEM_MATERIAL_MISSING);
            }
            MaterialDO m = materialMapper.selectById(it.getMaterialId());
            if (m == null || !tenantId.equals(m.getTenantId())) {
                throw new NotFoundException(ErrorMsg.materialNotFound(it.getMaterialId()));
            }
            it.setReturnId(returnId);
            returnItemMapper.insert(it);

            increaseStock(tenantId, returnId, docNo, it, m);
        }

        log.info("外协回料单创建: docNo={}, issue={}, 明细{}行", docNo, issueId, items.size());

        // 单据操作日志：回料单落库成功后记录，与业务同事务（原生 SQL 已返回自增 id）
        flowLogService.recordStatus(FlowBizTypeEnum.OUTSOURCING_RETURN, returnId, docNo,
                FlowActionEnum.RETURN_MATERIAL, null, 2,
                "外协回料，回料明细 " + items.size() + " 行");

        OutsourcingReturnDO saved = returnMapper.selectById(returnId);
        OutsourcingReturnVO vo = assembler.toVO(saved);
        assembler.fillItems(vo, returnItemMapper.selectList(
                new QueryWrapper<OutsourcingReturnItemDO>().eq("return_id", returnId)));
        fillNames(tenantId, List.of(vo));
        assembler.setLossQty(vo, lossByIssue(tenantId, vo.getIssueId()));
        return vo;
    }

    /** 超回校验：已回料总数(该 issue_id + material_id) + 本次数量 ≤ 该发料单对应明细发料数量 */
    private void checkOverReturn(Long tenantId, Long issueId, Long materialId, BigDecimal qty) {
        // 同 lossByIssue：原生 SQL 不经多租户插件，显式带 tenant_id 防跨租户读
        BigDecimal issued = nvl(jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(quantity),0) FROM t_outsourcing_issue_item "
                        + "WHERE issue_id = ? AND material_id = ? AND tenant_id = ?",
                BigDecimal.class, issueId, materialId, tenantId));
        BigDecimal returned = nvl(jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(ri.quantity),0) FROM t_outsourcing_return_item ri " +
                        "JOIN t_outsourcing_return r ON r.id = ri.return_id " +
                        "WHERE r.tenant_id = ? AND r.issue_id = ? AND ri.material_id = ? AND r.status = 2 AND r.is_deleted = FALSE",
                BigDecimal.class, tenantId, issueId, materialId));
        if (returned.add(qty).compareTo(issued) > 0) {
            throw new BizException(ErrorMsg.OUTSOURCING_RETURN_EXCEED);
        }
    }

    /** 回料加回库存（均价不变），并写 OS_RECEIVE 正流水 */
    private void increaseStock(Long tenantId, Long returnId, String docNo,
                               OutsourcingReturnItemDO it, MaterialDO m) {
        Map<String, Object> row = findStockForUpdate(tenantId, it.getMaterialId());
        if (row == null) {
            throw new BizException(ErrorMsg.outsourcingReturnNoStock(it.getMaterialId()));
        }
        Long stockId = ((Number) row.get("id")).longValue();
        Long warehouseId = ((Number) row.get("warehouse_id")).longValue();
        Long locationId = row.get("location_id") == null ? null : ((Number) row.get("location_id")).longValue();
        String batchNo = (String) row.get("batch_no");
        BigDecimal oldQty = nvl(asDecimal(row.get("quantity")));
        BigDecimal oldTon = asDecimal(row.get("quantity_ton"));
        BigDecimal oldSheet = asDecimal(row.get("quantity_sheet"));
        BigDecimal avgCost = asDecimal(row.get("avg_unit_cost"));

        BigDecimal addQty = it.getQuantity();
        BigDecimal addTon = null;
        BigDecimal addSheet = null;
        if (Boolean.TRUE.equals(m.getIsPlate())) {
            BigDecimal tonToSheet = m.getTonToSheet();
            if (tonToSheet == null || tonToSheet.compareTo(ZERO) <= 0) {
                throw new BizException(ErrorMsg.missingTonSheetFactor(m.getMaterialCode()));
            }
            addSheet = addQty;
            addTon = addQty.divide(tonToSheet, PLATE_SCALE, RoundingMode.HALF_UP);
        }

        BigDecimal newQty = oldQty.add(addQty);
        jdbcTemplate.update(
                "UPDATE t_stock SET quantity=?, quantity_ton=?, quantity_sheet=?, last_update_at=now() WHERE id=?",
                newQty,
                addTon == null ? oldTon : addOrNull(oldTon, addTon),
                addSheet == null ? oldSheet : addOrNull(oldSheet, addSheet),
                stockId);
        writeFlow(tenantId, warehouseId, locationId, it.getMaterialId(), batchNo,
                "OS_RECEIVE", returnId, docNo,
                addQty, addTon, addSheet, oldQty, newQty, avgCost);
    }

    // ==================== 作废 ====================

    @Transactional
    public void cancel(Long id) {
        Long tenantId = TenantContext.getTenantId();
        OutsourcingReturnDO ret = returnMapper.selectById(id);
        if (ret == null || !tenantId.equals(ret.getTenantId())) {
            throw new NotFoundException(ErrorMsg.OUTSOURCING_RETURN_NOT_FOUND);
        }
        if (ret.getStatus() == null || ret.getStatus() != 2) {
            throw new BizException(ErrorMsg.OUTSOURCING_RETURN_NOT_CANCELABLE);
        }
        List<OutsourcingReturnItemDO> items = returnItemMapper.selectList(
                new QueryWrapper<OutsourcingReturnItemDO>().eq("return_id", id));
        for (OutsourcingReturnItemDO it : items) {
            cancelOne(tenantId, ret, it);
        }
        ret.setStatus(1);
        returnMapper.updateById(ret);
        // 单据操作日志：作废落库成功后记录，与业务同事务
        flowLogService.recordStatus(FlowBizTypeEnum.OUTSOURCING_RETURN, ret.getId(), ret.getDocNo(),
                FlowActionEnum.CANCEL, 2, 1, "外协回料单作废，回滚明细 " + items.size() + " 行");
        log.info("外协回料单作废: docNo={}, 回滚明细{}行", ret.getDocNo(), items.size());
    }

    /** 作废单行：反向扣减库存，写 CANCEL_OS_RECEIVE 负流水 */
    private void cancelOne(Long tenantId, OutsourcingReturnDO ret, OutsourcingReturnItemDO it) {
        Map<String, Object> row = findStockForUpdate(tenantId, it.getMaterialId());
        MaterialDO m = materialMapper.selectById(it.getMaterialId());
        BigDecimal subQty = nvl(it.getQuantity());
        BigDecimal subTon = null;
        BigDecimal subSheet = null;
        if (m != null && Boolean.TRUE.equals(m.getIsPlate())) {
            BigDecimal tonToSheet = m.getTonToSheet();
            if (tonToSheet == null || tonToSheet.compareTo(ZERO) <= 0) {
                throw new BizException(ErrorMsg.missingTonSheetFactor(m.getMaterialCode()));
            }
            subSheet = subQty;
            subTon = subQty.divide(tonToSheet, PLATE_SCALE, RoundingMode.HALF_UP);
        }
        if (row == null) {
            throw new BizException(ErrorMsg.outsourcingReturnCancelNoStock(it.getMaterialId()));
        }
        Long stockId = ((Number) row.get("id")).longValue();
        Long warehouseId = ((Number) row.get("warehouse_id")).longValue();
        Long locationId = row.get("location_id") == null ? null : ((Number) row.get("location_id")).longValue();
        String batchNo = (String) row.get("batch_no");
        BigDecimal oldQty = nvl(asDecimal(row.get("quantity")));
        BigDecimal oldTon = asDecimal(row.get("quantity_ton"));
        BigDecimal oldSheet = asDecimal(row.get("quantity_sheet"));
        BigDecimal avgCost = asDecimal(row.get("avg_unit_cost"));
        if (oldQty.compareTo(subQty) < 0) {
            throw new BizException(ErrorMsg.outsourcingReturnCancelInsufficient(it.getMaterialId()));
        }
        BigDecimal newQty = oldQty.subtract(subQty);
        jdbcTemplate.update(
                "UPDATE t_stock SET quantity=?, quantity_ton=?, quantity_sheet=?, last_update_at=now() WHERE id=?",
                newQty,
                subTon == null ? oldTon : subOrNull(oldTon, subTon),
                subSheet == null ? oldSheet : subOrNull(oldSheet, subSheet),
                stockId);
        writeFlow(tenantId, warehouseId, locationId, it.getMaterialId(), batchNo,
                "CANCEL_OS_RECEIVE", ret.getId(), ret.getDocNo(),
                subQty.negate(), negate(subTon), negate(subSheet), oldQty, newQty, avgCost);
    }

    // ==================== t_stock 访问 ====================

    Map<String, Object> findStockForUpdate(Long tenantId, Long materialId) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT id, warehouse_id, location_id, batch_no, quantity, quantity_ton, quantity_sheet, avg_unit_cost " +
                        "FROM t_stock WHERE tenant_id = ? AND material_id = ? " +
                        "ORDER BY quantity DESC FOR UPDATE",
                tenantId, materialId);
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

    // ==================== 回填展示字段 ====================

    /** JdbcTemplate 联查 t_outsourcing_issue / t_production_order / t_supplier 带出单号与名称 */
    private void fillNames(Long tenantId, List<OutsourcingReturnVO> list) {
        if (list == null || list.isEmpty()) return;
        Map<Long, String> issueNos = new HashMap<>();
        for (Map<String, Object> r : jdbcTemplate.queryForList(
                "SELECT id, doc_no FROM t_outsourcing_issue WHERE tenant_id = ?", tenantId)) {
            issueNos.put(((Number) r.get("id")).longValue(), (String) r.get("doc_no"));
        }
        Map<Long, String> orderNos = new HashMap<>();
        for (Map<String, Object> r : jdbcTemplate.queryForList(
                "SELECT id, order_no FROM t_production_order WHERE tenant_id = ?", tenantId)) {
            orderNos.put(((Number) r.get("id")).longValue(), (String) r.get("order_no"));
        }
        Map<Long, String> supplierNames = new HashMap<>();
        for (Map<String, Object> r : jdbcTemplate.queryForList(
                "SELECT id, supplier_name FROM t_supplier WHERE tenant_id = ?", tenantId)) {
            supplierNames.put(((Number) r.get("id")).longValue(), (String) r.get("supplier_name"));
        }
        assembler.fillNames(list, issueNos, orderNos, supplierNames);
    }

    // ==================== 工具 ====================

    private Long currentUserId() {
        try {
            return StpUtil.getLoginIdAsLong();
        } catch (Exception e) {
            return null;
        }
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
