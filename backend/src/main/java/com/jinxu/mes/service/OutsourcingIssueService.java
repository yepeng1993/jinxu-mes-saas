package com.jinxu.mes.service;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jinxu.mes.assembler.OutsourcingIssueAssembler;
import com.jinxu.mes.common.exception.BizException;
import com.jinxu.mes.common.exception.NotFoundException;
import com.jinxu.mes.common.exception.ErrorMsg;
import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.dto.OutsourcingIssueCreateDTO;
import com.jinxu.mes.entity.MaterialDO;
import com.jinxu.mes.entity.OutsourcingIssueDO;
import com.jinxu.mes.entity.OutsourcingIssueItemDO;
import com.jinxu.mes.entity.StockFlowDO;
import com.jinxu.mes.enums.FlowActionEnum;
import com.jinxu.mes.enums.FlowBizTypeEnum;
import com.jinxu.mes.mapper.MaterialMapper;
import com.jinxu.mes.mapper.OutsourcingIssueItemMapper;
import com.jinxu.mes.mapper.OutsourcingIssueMapper;
import com.jinxu.mes.mapper.StockFlowMapper;
import com.jinxu.mes.tenant.TenantContext;
import com.jinxu.mes.vo.OutsourcingIssueVO;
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
 * 外协发料服务（OS_SEND：扣减库存、写流水）
 * ★ R1：单价唯一来源 = t_stock.avg_unit_cost（移动加权均价）
 * ★ R2：扣减前 FOR UPDATE 加锁校验，绝不出现负库存
 * ★ R4：任一 t_stock 变动必写 t_stock_flow，after − before == quantity
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OutsourcingIssueService {

    private final OutsourcingIssueMapper issueMapper;
    private final OutsourcingIssueItemMapper issueItemMapper;
    private final MaterialMapper materialMapper;
    private final DocNoService docNoService;
    private final StockFlowMapper stockFlowMapper;
    private final JdbcTemplate jdbcTemplate;
    private final OutsourcingIssueAssembler assembler;
    private final FlowLogService flowLogService;

    private static final String DOC_TYPE = "OS_ISSUE";
    private static final int PLATE_SCALE = 4;
    private static final BigDecimal ZERO = BigDecimal.ZERO;

    // ==================== 查询 ====================

    public PageResult<OutsourcingIssueVO> page(long page, long pageSize, String keyword,
                                             Long orderId, Long supplierId, Integer status) {
        Long tenantId = TenantContext.getTenantId();
        QueryWrapper<OutsourcingIssueDO> qw = new QueryWrapper<>();
        qw.eq("tenant_id", tenantId);
        if (keyword != null && !keyword.isBlank()) {
            qw.like("doc_no", keyword);
        }
        if (orderId != null) qw.eq("order_id", orderId);
        if (supplierId != null) qw.eq("supplier_id", supplierId);
        if (status != null) qw.eq("status", status);
        qw.orderByDesc("created_at");
        Page<OutsourcingIssueDO> p = issueMapper.selectPage(Page.of(page, pageSize), qw);
        List<OutsourcingIssueVO> vos = assembler.toVOList(p.getRecords());
        fillNames(tenantId, vos);
        return PageResult.of(vos, p.getTotal(), page, pageSize);
    }

    public OutsourcingIssueVO getById(Long id) {
        Long tenantId = TenantContext.getTenantId();
        OutsourcingIssueDO issue = issueMapper.selectById(id);
        if (issue == null || !tenantId.equals(issue.getTenantId())) {
            throw new NotFoundException(ErrorMsg.OUTSOURCING_ISSUE_NOT_FOUND);
        }
        OutsourcingIssueVO vo = assembler.toVO(issue);
        assembler.fillItems(vo, listItems(id));
        fillNames(tenantId, List.of(vo));
        return vo;
    }

    public List<OutsourcingIssueItemDO> listItems(Long issueId) {
        return issueItemMapper.selectList(new QueryWrapper<OutsourcingIssueItemDO>()
                .eq("issue_id", issueId));
    }

    // ==================== 创建发料 ====================

    /**
     * 新建外协发料单：写头 + 扣减库存 + 写明细 + 写 OS_SEND 负流水
     *
     * @param dto 发料请求（含工单、供应商、发料日期、备注与明细）
     */
    @Transactional
    public OutsourcingIssueVO create(OutsourcingIssueCreateDTO dto) {
        Long tenantId = TenantContext.getTenantId();
        if (dto == null || dto.getOrderId() == null) {
            throw new BizException(ErrorMsg.OUTSOURCING_ORDER_REQUIRED);
        }
        if (dto.getSupplierId() == null) {
            throw new BizException(ErrorMsg.OUTSOURCING_SUPPLIER_REQUIRED);
        }
        OutsourcingIssueDO issue = assembler.toDO(dto);
        List<OutsourcingIssueItemDO> items = assembler.toItemDOList(dto.getItems());
        if (items == null || items.isEmpty()) {
            throw new BizException(ErrorMsg.OUTSOURCING_ISSUE_ITEM_EMPTY);
        }

        String docNo = (issue.getDocNo() == null || issue.getDocNo().isBlank())
                ? docNoService.generate(DOC_TYPE, "FL", "t_outsourcing_issue") : issue.getDocNo();
        LocalDate date = issue.getIssueDate() != null ? issue.getIssueDate() : LocalDate.now();
        String rmk = issue.getRemark();

        BigDecimal totalQty = ZERO;
        for (OutsourcingIssueItemDO it : items) {
            if (it.getQuantity() == null || it.getQuantity().compareTo(ZERO) <= 0) {
                throw new BizException(ErrorMsg.OUTSOURCING_ISSUE_QTY_POSITIVE);
            }
            totalQty = totalQty.add(it.getQuantity());
        }

        // 1. 写头
        Long issueId = jdbcTemplate.queryForObject(
                "INSERT INTO t_outsourcing_issue (tenant_id, doc_no, order_id, supplier_id, issue_date, total_qty, remark, status, created_at, updated_at, is_deleted) " +
                        "VALUES (?,?,?,?,?,?,?,?, now(), now(), FALSE) RETURNING id",
                Long.class,
                tenantId, docNo, issue.getOrderId(), issue.getSupplierId(), date, totalQty, rmk, 2);

        // 2. 逐行：加锁校验 → 扣减库存 → 写明细 → 写流水
        for (OutsourcingIssueItemDO it : items) {
            if (it.getMaterialId() == null) {
                throw new BizException(ErrorMsg.OUTSOURCING_ISSUE_ITEM_MATERIAL_MISSING);
            }
            MaterialDO m = materialMapper.selectById(it.getMaterialId());
            if (m == null || !tenantId.equals(m.getTenantId())) {
                throw new NotFoundException(ErrorMsg.materialNotFound(it.getMaterialId()));
            }
            if (it.getQuantity().compareTo(ZERO) <= 0) {
                throw new BizException(ErrorMsg.outsourcingIssueQtyPositive(it.getMaterialId()));
            }

            // 外协发料单无仓库字段：按 租户+物料 锁定库存行
            Map<String, Object> row = findStockForUpdate(tenantId, it.getMaterialId());
            if (row == null) {
                throw new BizException(ErrorMsg.stockInsufficient(it.getMaterialId()));
            }
            BigDecimal oldQty = nvl(asDecimal(row.get("quantity")));
            BigDecimal sendQty = it.getQuantity();
            if (oldQty.compareTo(sendQty) < 0) {
                throw new BizException(ErrorMsg.stockInsufficient(it.getMaterialId(), oldQty, "发料", sendQty));
            }
            Long stockId = ((Number) row.get("id")).longValue();
            Long warehouseId = ((Number) row.get("warehouse_id")).longValue();
            Long locationId = row.get("location_id") == null ? null : ((Number) row.get("location_id")).longValue();
            String batchNo = (String) row.get("batch_no");
            BigDecimal avgCost = asDecimal(row.get("avg_unit_cost")); // 单价的唯一来源
            BigDecimal oldTon = asDecimal(row.get("quantity_ton"));
            BigDecimal oldSheet = asDecimal(row.get("quantity_sheet"));

            // 板材：按张换算吨（吨 = 张 / ton_to_sheet）；非板材：吨/张留 NULL
            BigDecimal sendTon = null;
            BigDecimal sendSheet = null;
            if (Boolean.TRUE.equals(m.getIsPlate())) {
                BigDecimal tonToSheet = m.getTonToSheet();
                if (tonToSheet == null || tonToSheet.compareTo(ZERO) <= 0) {
                    throw new BizException(ErrorMsg.missingTonSheetFactor(m.getMaterialCode()));
                }
                sendSheet = sendQty;
                sendTon = sendQty.divide(tonToSheet, PLATE_SCALE, RoundingMode.HALF_UP);
            }

            // 扣减数量（均价不变）
            BigDecimal newQty = oldQty.subtract(sendQty);
            jdbcTemplate.update(
                    "UPDATE t_stock SET quantity=?, quantity_ton=?, quantity_sheet=?, last_update_at=now() WHERE id=?",
                    newQty,
                    sendTon == null ? oldTon : subOrNull(oldTon, sendTon),
                    sendSheet == null ? oldSheet : subOrNull(oldSheet, sendSheet),
                    stockId);

            // 明细单价取扣减前该行的移动加权均价
            it.setIssueId(issueId);
            it.setUnitCost(avgCost);
            it.setAmount(sendQty.multiply(nvl(avgCost)).setScale(2, RoundingMode.HALF_UP));
            issueItemMapper.insert(it);

            // R4：发料必有负流水
            writeFlow(tenantId, warehouseId, locationId, it.getMaterialId(), batchNo,
                    "OS_SEND", issueId, docNo,
                    sendQty.negate(), negate(sendTon), negate(sendSheet),
                    oldQty, newQty, avgCost);
        }

        log.info("外协发料单创建: docNo={}, order={}, 明细{}行", docNo, issue.getOrderId(), items.size());

        // 单据操作日志：发料单落库成功后记录，与业务同事务（原生 SQL 已返回自增 id）
        flowLogService.recordStatus(FlowBizTypeEnum.OUTSOURCING_ISSUE, issueId, docNo,
                FlowActionEnum.ISSUE_MATERIAL, null, 2,
                "外协发料，发料明细 " + items.size() + " 行");

        OutsourcingIssueDO saved = issueMapper.selectById(issueId);
        OutsourcingIssueVO vo = assembler.toVO(saved);
        assembler.fillItems(vo, listItems(issueId));
        fillNames(tenantId, List.of(vo));
        return vo;
    }

    // ==================== 作废 ====================

    @Transactional
    public void cancel(Long id) {
        Long tenantId = TenantContext.getTenantId();
        OutsourcingIssueDO issue = issueMapper.selectById(id);
        if (issue == null || !tenantId.equals(issue.getTenantId())) {
            throw new NotFoundException(ErrorMsg.OUTSOURCING_ISSUE_NOT_FOUND);
        }
        if (issue.getStatus() == null || issue.getStatus() != 2) {
            throw new BizException(ErrorMsg.OUTSOURCING_ISSUE_NOT_CANCELABLE);
        }

        List<OutsourcingIssueItemDO> items = listItems(id);
        for (OutsourcingIssueItemDO it : items) {
            cancelOne(tenantId, issue, it);
        }

        issue.setStatus(1);
        issueMapper.updateById(issue);
        // 单据操作日志：作废落库成功后记录，与业务同事务
        flowLogService.recordStatus(FlowBizTypeEnum.OUTSOURCING_ISSUE, issue.getId(), issue.getDocNo(),
                FlowActionEnum.CANCEL, 2, 1, "外协发料单作废，回滚明细 " + items.size() + " 行");
        log.info("外协发料单作废: docNo={}, 回滚明细{}行", issue.getDocNo(), items.size());
    }

    /** 作废单行：反向加回库存（均价不变），写 CANCEL_OS_SEND 正流水 */
    private void cancelOne(Long tenantId, OutsourcingIssueDO issue, OutsourcingIssueItemDO it) {
        Map<String, Object> row = findStockForUpdate(tenantId, it.getMaterialId());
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
            throw new BizException(ErrorMsg.outsourcingIssueCancelNoStock(it.getMaterialId()));
        }
        Long stockId = ((Number) row.get("id")).longValue();
        Long warehouseId = ((Number) row.get("warehouse_id")).longValue();
        Long locationId = row.get("location_id") == null ? null : ((Number) row.get("location_id")).longValue();
        String batchNo = (String) row.get("batch_no");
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
        writeFlow(tenantId, warehouseId, locationId, it.getMaterialId(), batchNo,
                "CANCEL_OS_SEND", issue.getId(), issue.getDocNo(),
                addQty, addTon, addSheet, oldQty, newQty, avgCost);
    }

    // ==================== t_stock 访问 ====================

    /**
     * 按 租户 + 物料 加 FOR UPDATE 行锁查询（发料单无仓库字段，取库存量最大的一行）
     */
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

    /** JdbcTemplate 联查 t_production_order / t_supplier 带出工单号与供应商名 */
    private void fillNames(Long tenantId, List<OutsourcingIssueVO> list) {
        if (list == null || list.isEmpty()) return;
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
        assembler.fillNames(list, orderNos, supplierNames);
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
