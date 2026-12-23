package com.jinxu.mes.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.jinxu.mes.common.exception.BizException;
import com.jinxu.mes.common.exception.ErrorMsg;
import com.jinxu.mes.entity.MaterialDO;
import com.jinxu.mes.entity.ProductionOrderDO;
import com.jinxu.mes.entity.StockDO;
import com.jinxu.mes.entity.WarehouseDO;
import com.jinxu.mes.mapper.MaterialMapper;
import com.jinxu.mes.mapper.ProductionOrderMapper;
import com.jinxu.mes.mapper.StockMapper;
import com.jinxu.mes.mapper.WarehouseMapper;
import com.jinxu.mes.tenant.TenantContext;
import com.jinxu.mes.vo.ProductionReportVO;
import com.jinxu.mes.vo.StockReportVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 报表服务（只读聚合）
 * <p>生产报表按工单聚合，库存报表按「物料 + 仓库」聚合，均在 Java 侧完成分组，不写 XML。</p>
 */
@Service
@RequiredArgsConstructor
public class ReportService {

    /** 完工率保留小数位 */
    private static final int RATE_SCALE = 4;

    private final ProductionOrderMapper productionOrderMapper;
    private final StockMapper stockMapper;
    private final MaterialMapper materialMapper;
    private final WarehouseMapper warehouseMapper;

    /**
     * 生产报表：按工单聚合完工情况
     *
     * @param period 期间 yyyy-MM（可空；非空时按工单创建时间的年月过滤）
     */
    public List<ProductionReportVO> productionReport(String period) {
        Long tenantId = TenantContext.getTenantId();
        QueryWrapper<ProductionOrderDO> qw = new QueryWrapper<>();
        qw.eq("tenant_id", tenantId);
        if (period != null && !period.isBlank()) {
            YearMonth ym = parsePeriod(period);
            qw.ge("created_at", ym.atDay(1).atStartOfDay());
            qw.lt("created_at", ym.plusMonths(1).atDay(1).atStartOfDay());
        }
        qw.orderByDesc("id");
        List<ProductionOrderDO> orders = productionOrderMapper.selectList(qw);

        List<ProductionReportVO> list = new ArrayList<>(orders.size());
        for (ProductionOrderDO o : orders) {
            ProductionReportVO vo = new ProductionReportVO();
            vo.setOrderNo(o.getOrderNo());
            vo.setProductName(o.getProductNameSnapshot());
            vo.setPlanQuantity(o.getPlanQuantity());
            vo.setFinishedQty(o.getFinishedQty());
            vo.setDefectQty(o.getDefectQty());
            vo.setFinishRate(calcFinishRate(o.getFinishedQty(), o.getPlanQuantity()));
            list.add(vo);
        }
        return list;
    }

    /**
     * 库存报表：按「物料 + 仓库」聚合结存数量
     */
    public List<StockReportVO> stockReport() {
        Long tenantId = TenantContext.getTenantId();
        List<StockDO> stocks = stockMapper.selectList(new QueryWrapper<StockDO>().eq("tenant_id", tenantId));

        Map<Long, MaterialDO> materialMap = loadMaterials(stocks);
        Map<Long, WarehouseDO> warehouseMap = loadWarehouses(stocks);

        Map<String, StockReportVO> agg = new LinkedHashMap<>();
        for (StockDO s : stocks) {
            String key = s.getMaterialId() + "#" + s.getWarehouseId();
            StockReportVO vo = agg.get(key);
            if (vo == null) {
                vo = new StockReportVO();
                MaterialDO m = materialMap.get(s.getMaterialId());
                WarehouseDO w = warehouseMap.get(s.getWarehouseId());
                vo.setMaterialCode(m != null ? m.getMaterialCode() : null);
                vo.setMaterialName(m != null ? m.getMaterialName() : null);
                vo.setWarehouseName(w != null ? w.getWarehouseName() : null);
                vo.setQuantity(BigDecimal.ZERO);
                agg.put(key, vo);
            }
            BigDecimal qty = s.getQuantity() != null ? s.getQuantity() : BigDecimal.ZERO;
            vo.setQuantity(vo.getQuantity().add(qty));
        }

        List<StockReportVO> list = new ArrayList<>(agg.values());
        list.sort(Comparator.comparing(StockReportVO::getMaterialCode,
                        Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(StockReportVO::getWarehouseName,
                        Comparator.nullsLast(Comparator.naturalOrder())));
        return list;
    }

    /** 完工率 = 已完工数量 / 计划数量（保留 4 位小数；计划为 0/空时返回 0） */
    private BigDecimal calcFinishRate(BigDecimal finishedQty, BigDecimal planQuantity) {
        if (finishedQty == null || planQuantity == null || planQuantity.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO;
        }
        return finishedQty.divide(planQuantity, RATE_SCALE, RoundingMode.HALF_UP);
    }

    /** 解析 yyyy-MM 期间，非法则抛参数异常 */
    private YearMonth parsePeriod(String period) {
        try {
            return YearMonth.parse(period);
        } catch (DateTimeParseException e) {
            throw new BizException(ErrorMsg.paramInvalid(period));
        }
    }

    /** 批量加载涉及的物料 */
    private Map<Long, MaterialDO> loadMaterials(List<StockDO> stocks) {
        Set<Long> ids = stocks.stream().map(StockDO::getMaterialId)
                .filter(java.util.Objects::nonNull).collect(Collectors.toSet());
        if (ids.isEmpty()) {
            return new HashMap<>();
        }
        return materialMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(MaterialDO::getId, m -> m));
    }

    /** 批量加载涉及的仓库 */
    private Map<Long, WarehouseDO> loadWarehouses(List<StockDO> stocks) {
        Set<Long> ids = stocks.stream().map(StockDO::getWarehouseId)
                .filter(java.util.Objects::nonNull).collect(Collectors.toSet());
        if (ids.isEmpty()) {
            return new HashMap<>();
        }
        return warehouseMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(WarehouseDO::getId, w -> w));
    }
}
