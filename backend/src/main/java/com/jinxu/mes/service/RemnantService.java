package com.jinxu.mes.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jinxu.mes.assembler.RemnantAssembler;
import com.jinxu.mes.common.exception.BizException;
import com.jinxu.mes.common.exception.NotFoundException;
import com.jinxu.mes.common.exception.ErrorMsg;
import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.common.util.DateUtils;
import com.jinxu.mes.dto.RemnantCreateDTO;
import com.jinxu.mes.dto.RemnantMatchDTO;
import com.jinxu.mes.entity.MaterialDO;
import com.jinxu.mes.entity.ProductionOrderDO;
import com.jinxu.mes.entity.RemnantDO;
import com.jinxu.mes.entity.WarehouseDO;
import com.jinxu.mes.enums.FlowActionEnum;
import com.jinxu.mes.enums.FlowBizTypeEnum;
import com.jinxu.mes.mapper.MaterialMapper;
import com.jinxu.mes.mapper.ProductionOrderMapper;
import com.jinxu.mes.mapper.RemnantMapper;
import com.jinxu.mes.mapper.WarehouseMapper;
import com.jinxu.mes.tenant.TenantContext;
import com.jinxu.mes.vo.RemnantMatchVO;
import com.jinxu.mes.vo.RemnantVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * ★ 余料台账服务（核心差异化）
 * - 手动登记
 * - 工单完工时由外部调用自动生成（下料后余料）
 * - 余料转移库位
 * - 余料领料（在 StockOutDO 模块中引用）
 *
 * 自动生成链路:
 *   ProductionOrderService.complete() → RemnantService.autoGenByOrder()
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RemnantService {

    /** 去重键前缀：余料待处置（不带日期，办结前一直挂） */
    private static final String DEDUP_REMNANT_IDLE = "TODO:REMNANT_IDLE:";

    private final RemnantMapper remnantMapper;
    private final MaterialMapper materialMapper;
    private final WarehouseMapper warehouseMapper;
    private final ProductionOrderMapper productionOrderMapper;
    private final JdbcTemplate jdbcTemplate;
    private final RemnantAssembler remnantAssembler;
    private final FlowLogService flowLogService;
    private final NotifyService notifyService;

    /**
     * 分页查询（支持按来源工单 / 物料 / 状态筛选）
     */
    public PageResult<RemnantVO> page(long page, long pageSize,
                                    Long sourceOrderId, Long materialId, Integer status,
                                    String keyword) {
        QueryWrapper<RemnantDO> qw = new QueryWrapper<>();
        qw.eq("tenant_id", TenantContext.getTenantId());
        if (sourceOrderId != null) qw.eq("source_order_id", sourceOrderId);
        if (materialId != null) qw.eq("material_id", materialId);
        if (status != null) qw.eq("status", status);
        if (keyword != null && !keyword.isBlank()) {
            qw.and(w -> w.like("remnant_no", keyword)
                    .or().like("material_grade", keyword));
        }
        qw.orderByDesc("created_at");
        Page<RemnantDO> p = remnantMapper.selectPage(Page.of(page, pageSize), qw);
        return PageResult.of(remnantAssembler.toVOList(p.getRecords()), p.getTotal(), page, pageSize);
    }

    /**
     * 按来源工单查询可用余料（status=1），供领料/工单页选用
     */
    public List<RemnantVO> listAvailableBySourceOrder(Long orderId) {
        return remnantAssembler.toVOList(
                remnantMapper.selectAvailableBySourceOrder(TenantContext.getTenantId(), orderId));
    }

    /**
     * ★ 余料优先选料（智能选料）
     *
     * <p>依据零件尺寸（幅宽×长度）+ 板材物料（或材质+厚度），从可用余料中筛出能容纳该零件的余料，
     * 计算每块余料最多可切件数与面积利用率，并按「够用且最小」优先排序：
     * 先按余料面积升序，面积相同再按利用率降序。</p>
     *
     * <p>可切件数口径：正向排布 {@code floor(w/pw)*floor(l/pl)} 与旋转 90° 排布
     * {@code floor(w/pl)*floor(l/pw)} 取较大值（仅在允许旋转时考虑旋转）。</p>
     *
     * @param dto 选料请求（零件尺寸、数量、板材物料/材质厚度、是否允许旋转）
     * @return 按「够用且最小」优先排序的可选余料列表（含 fitQty 与 utilization）
     */
    public List<RemnantMatchVO> match(RemnantMatchDTO dto) {
        BigDecimal partWidthMm = dto.getPartWidthMm();
        BigDecimal partLengthMm = dto.getPartLengthMm();
        // 防御性校验：D 层注解之外，服务层再兜底一次
        if (partWidthMm == null || partLengthMm == null
                || partWidthMm.compareTo(BigDecimal.ZERO) <= 0
                || partLengthMm.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BizException(ErrorMsg.REMNANT_MATCH_PART_SIZE_INVALID);
        }
        boolean allowRotate = !Boolean.FALSE.equals(dto.getAllowRotate());

        // 1. 查询可用余料（按物料或材质+厚度匹配），预排序减少后端排序开销
        QueryWrapper<RemnantDO> qw = new QueryWrapper<>();
        qw.eq("tenant_id", TenantContext.getTenantId());
        qw.eq("status", 1);
        if (dto.getMaterialId() != null) {
            qw.eq("material_id", dto.getMaterialId());
        } else {
            if (dto.getMaterialGrade() != null && !dto.getMaterialGrade().isBlank()) {
                qw.eq("material_grade", dto.getMaterialGrade());
            }
            if (dto.getThicknessMm() != null) {
                qw.eq("thickness_mm", dto.getThicknessMm());
            }
        }
        qw.orderByAsc("width_mm");
        List<RemnantDO> remnants = remnantMapper.selectList(qw);
        if (remnants.isEmpty()) {
            return new ArrayList<>();
        }

        // 2. 逐条计算可切件数 / 利用率，过滤放不下的余料
        List<RemnantMatchVO> result = new ArrayList<>();
        Map<Long, Long> remnantWarehouseId = new HashMap<>();
        for (RemnantDO r : remnants) {
            BigDecimal widthMm = r.getWidthMm();
            BigDecimal lengthMm = r.getLengthMm();
            if (widthMm == null || lengthMm == null
                    || widthMm.compareTo(BigDecimal.ZERO) <= 0
                    || lengthMm.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            // 正向 / 旋转 是否能放下
            boolean fitNormal = widthMm.compareTo(partWidthMm) >= 0 && lengthMm.compareTo(partLengthMm) >= 0;
            boolean fitRotate = allowRotate
                    && widthMm.compareTo(partLengthMm) >= 0 && lengthMm.compareTo(partWidthMm) >= 0;
            if (!fitNormal && !fitRotate) {
                continue;
            }
            // 可切件数：正向网格与旋转网格取较大值
            long fitQtyNormal = gridCount(widthMm, partWidthMm) * gridCount(lengthMm, partLengthMm);
            long fitQtyRotate = 0L;
            if (allowRotate) {
                fitQtyRotate = gridCount(widthMm, partLengthMm) * gridCount(lengthMm, partWidthMm);
            }
            long fitQty = Math.max(fitQtyNormal, fitQtyRotate);
            if (fitQty <= 0) {
                continue;
            }
            // 利用率 = 零件面积 × 可切件数 / 余料面积 × 100，保留 2 位小数
            BigDecimal remnantArea = widthMm.multiply(lengthMm);
            BigDecimal usedArea = partWidthMm.multiply(partLengthMm).multiply(BigDecimal.valueOf(fitQty));
            BigDecimal utilization = usedArea.multiply(BigDecimal.valueOf(100))
                    .divide(remnantArea, 2, RoundingMode.HALF_UP);

            RemnantMatchVO vo = new RemnantMatchVO();
            vo.setRemnantId(r.getId());
            vo.setRemnantNo(r.getRemnantNo());
            vo.setMaterialId(r.getMaterialId());
            vo.setMaterialGrade(r.getMaterialGrade());
            vo.setThicknessMm(r.getThicknessMm());
            vo.setWidthMm(widthMm);
            vo.setLengthMm(lengthMm);
            vo.setWeightKg(r.getWeightKg());
            vo.setWarehouseId(r.getWarehouseId());
            vo.setFitQty((int) fitQty);
            vo.setNeedRotate(!fitNormal);
            vo.setUtilization(utilization);
            result.add(vo);
            remnantWarehouseId.put(r.getId(), r.getWarehouseId());
        }
        if (result.isEmpty()) {
            return new ArrayList<>();
        }

        // 3. 批量填充物料与仓库展示名（避免 N+1）
        fillDisplayNames(result, remnantWarehouseId);

        // 4. 排序：够用且最小优先 → 余料面积升序；面积相同则利用率降序
        result.sort(Comparator
                .comparing((RemnantMatchVO v) -> v.getWidthMm().multiply(v.getLengthMm()))
                .thenComparing(RemnantMatchVO::getUtilization, Comparator.reverseOrder()));
        return result;
    }

    /** 网格可排数（向下取整，避免浮点误差） */
    private static long gridCount(BigDecimal outer, BigDecimal inner) {
        return outer.divide(inner, 0, RoundingMode.DOWN).longValue();
    }

    /**
     * 批量填充展示字段：物料编码/名称、仓库名称（批量查询，避免 N+1）
     *
     * @param list                选料结果
     * @param remnantWarehouseMap 余料ID → 仓库ID
     */
    private void fillDisplayNames(List<RemnantMatchVO> list, Map<Long, Long> remnantWarehouseMap) {
        Set<Long> materialIds = list.stream()
                .map(RemnantMatchVO::getMaterialId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, MaterialDO> materialMap = materialIds.isEmpty() ? Map.of()
                : materialMapper.selectBatchIds(materialIds).stream()
                .collect(Collectors.toMap(MaterialDO::getId, Function.identity(), (a, b) -> a));

        Set<Long> warehouseIds = remnantWarehouseMap.values().stream()
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, WarehouseDO> warehouseMap = warehouseIds.isEmpty() ? Map.of()
                : warehouseMapper.selectBatchIds(warehouseIds).stream()
                .collect(Collectors.toMap(WarehouseDO::getId, Function.identity(), (a, b) -> a));

        for (RemnantMatchVO vo : list) {
            MaterialDO m = materialMap.get(vo.getMaterialId());
            if (m != null) {
                vo.setMaterialCode(m.getMaterialCode());
                vo.setMaterialName(m.getMaterialName());
            }
            WarehouseDO w = warehouseMap.get(remnantWarehouseMap.get(vo.getRemnantId()));
            if (w != null) {
                vo.setWarehouseName(w.getWarehouseName());
            }
        }
    }

    /**
     * 新增（手动登记）
     */
    @Transactional
    public RemnantVO manualCreate(RemnantCreateDTO dto) {
        RemnantDO remnant = remnantAssembler.toDO(dto);
        remnant.setRemnantNo(generateRemnantNo());
        remnant.setIsAutoGen(false);
        remnant.setStatus(1); // 可用

        // 查物料取密度，估算重量
        if (remnant.getMaterialId() != null) {
            MaterialDO m = materialMapper.selectById(remnant.getMaterialId());
            if (m != null && m.getDensity() != null) {
                remnant.setMaterialGrade(m.getMaterialGrade());
                remnant.setThicknessMm(m.getThicknessMm());
                remnant.calcWeight(m.getDensity());
            }
        }
        remnantMapper.insert(remnant);
        // 单据操作日志：手动登记余料，落库成功后记录，与业务同事务
        flowLogService.recordStatus(FlowBizTypeEnum.REMNANT, remnant.getId(), remnant.getRemnantNo(),
                FlowActionEnum.REGISTER, null, remnant.getStatus(), "手动登记余料");
        return remnantAssembler.toVO(remnant);
    }

    /**
     * ★ 自动生成余料（工单完工时调用）
     * 此方法由 ProductionOrderService.complete() 触发
     *
     * @param orderId      来源工单
     * @param materialId   原板材物料
     * @param remainWidth  剩余幅宽
     * @param remainLength 剩余长度
     * @param warehouseId  入库仓库
     */
    @Transactional
    public RemnantDO autoGenByOrder(Long orderId, Long materialId,
                                   BigDecimal remainWidth, BigDecimal remainLength,
                                   Long warehouseId) {
        // 校验工单
        ProductionOrderDO order = productionOrderMapper.selectById(orderId);
        if (order == null || !order.getTenantId().equals(TenantContext.getTenantId())) {
            throw new NotFoundException(ErrorMsg.ORDER_NOT_FOUND);
        }
        // 校验物料
        MaterialDO m = materialMapper.selectById(materialId);
        if (m == null) throw new NotFoundException(ErrorMsg.materialNotFound());
        if (!Boolean.TRUE.equals(m.getIsPlate())) {
            throw new BizException(ErrorMsg.REMNANT_ONLY_PLATE);
        }

        RemnantDO r = new RemnantDO();
        r.setSourceOrderId(orderId);
        r.setMaterialId(materialId);
        r.setMaterialGrade(m.getMaterialGrade());
        r.setThicknessMm(m.getThicknessMm());
        r.setWidthMm(remainWidth);
        r.setLengthMm(remainLength);
        r.setWarehouseId(warehouseId);
        r.setIsAutoGen(true);
        r.setStatus(1);

        // 估算重量
        if (m.getDensity() != null) {
            r.calcWeight(m.getDensity());
        }

        // 编号
        r.setRemnantNo(generateRemnantNo());

        remnantMapper.insert(r);
        log.info("余料自动生成: order={}, material={}, size={}x{}mm, weight={}kg",
                order.getOrderNo(), m.getMaterialCode(), remainWidth, remainLength, r.getWeightKg());
        // 单据操作日志：工单完工自动生成余料，系统自动触发
        flowLogService.recordSystemStatus(FlowBizTypeEnum.REMNANT, r.getId(), r.getRemnantNo(),
                FlowActionEnum.CREATE, null, r.getStatus(),
                "工单 " + order.getOrderNo() + " 完工自动生成余料");
        return r;
    }

    /**
     * 余料转移库位
     */
    @Transactional
    public void transfer(Long remnantId, Long newWarehouseId, Long newLocationId) {
        RemnantDO r = remnantMapper.selectById(remnantId);
        if (r == null || !r.getStatus().equals(1)) {
            throw new BizException(ErrorMsg.REMNANT_UNAVAILABLE);
        }
        // 变更前库位：用于日志记录 原库位 → 新库位
        Long oldWarehouseId = r.getWarehouseId();
        Long oldLocationId = r.getLocationId();
        r.setWarehouseId(newWarehouseId);
        r.setLocationId(newLocationId);
        remnantMapper.updateById(r);
        // 单据操作日志：改库位为关键动作，不涉及状态变更
        flowLogService.recordAction(FlowBizTypeEnum.REMNANT, r.getId(), r.getRemnantNo(),
                FlowActionEnum.TRANSFER,
                "库位变更：仓库/库位 " + oldWarehouseId + "/" + oldLocationId
                        + " → " + newWarehouseId + "/" + newLocationId);
    }

    /**
     * 报废
     */
    @Transactional
    public void scrap(Long remnantId) {
        RemnantDO r = remnantMapper.selectById(remnantId);
        if (r == null) throw new NotFoundException(ErrorMsg.REMNANT_NOT_FOUND);
        // 变更前状态：报废前状态，用于日志记录
        Integer fromStatus = r.getStatus();
        r.setStatus(3);
        remnantMapper.updateById(r);
        // 单据操作日志：余料报废，落库成功后记录，与业务同事务
        flowLogService.recordStatus(FlowBizTypeEnum.REMNANT, r.getId(), r.getRemnantNo(),
                FlowActionEnum.SCRAP, fromStatus, 3, "余料报废");
        // 处置办结：报废即关闭「余料待处置」待办
        notifyService.revoke(DEDUP_REMNANT_IDLE + r.getId());
    }

    /**
     * 标记为已领用（领料出库时调用）
     * <p>仅“可用(status=1)”的余料可被领用；已领用重复领用抛 {@code REMNANT_ALREADY_USED}，
     * 已报废等其它不可用状态抛 {@code REMNANT_UNAVAILABLE}。跨租户按不存在处理。</p>
     *
     * @param remnantId  余料ID
     * @param stockOutId 领用该余料的出库单ID
     */
    @Transactional
    public void markUsed(Long remnantId, Long stockOutId) {
        RemnantDO r = remnantMapper.selectById(remnantId);
        if (r == null || !TenantContext.getTenantId().equals(r.getTenantId())) {
            throw new NotFoundException(ErrorMsg.REMNANT_NOT_FOUND);
        }
        if (!Integer.valueOf(1).equals(r.getStatus())) {
            if (Integer.valueOf(2).equals(r.getStatus())) {
                throw new BizException(ErrorMsg.REMNANT_ALREADY_USED);
            }
            throw new BizException(ErrorMsg.REMNANT_UNAVAILABLE);
        }
        r.setStatus(2);
        r.setUsedByOutId(stockOutId);
        remnantMapper.updateById(r);
        // 单据操作日志：领料出库联动标记余料已领用，系统自动触发，与业务同事务
        flowLogService.recordSystemStatus(FlowBizTypeEnum.REMNANT, r.getId(), r.getRemnantNo(),
                FlowActionEnum.USE, 1, 2, "余料被领用，出库单ID=" + stockOutId);
        // 处置办结：领用即关闭「余料待处置」待办
        notifyService.revoke(DEDUP_REMNANT_IDLE + r.getId());
    }

    /**
     * 编号生成（YL + 日期 + 4位序号，口径字典 C.2.5）
     */
    private String generateRemnantNo() {
        String prefix = "YL";
        String date = DateUtils.todayCompact();
        // 查今日最大序号
        String todayPrefix = prefix + date;
        Integer seq = jdbcTemplate.queryForObject(
                "SELECT COALESCE(MAX(CAST(SUBSTRING(remnant_no, LENGTH(?) + 1) AS INTEGER)),0) " +
                        "FROM t_remnant WHERE tenant_id = ? AND remnant_no LIKE ?",
                Integer.class, prefix + date, TenantContext.getTenantId(), todayPrefix + "%");
        return todayPrefix + String.format("%04d", (seq == null ? 0 : seq) + 1);
    }

    /**
     * 详情
     */
    public RemnantVO getById(Long id) {
        RemnantDO r = remnantMapper.selectById(id);
        if (r == null || !r.getTenantId().equals(TenantContext.getTenantId())) {
            throw new NotFoundException(ErrorMsg.REMNANT_NOT_FOUND);
        }
        return remnantAssembler.toVO(r);
    }
}
