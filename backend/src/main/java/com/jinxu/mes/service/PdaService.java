package com.jinxu.mes.service;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.jinxu.mes.common.exception.BizException;
import com.jinxu.mes.common.exception.NotFoundException;
import com.jinxu.mes.common.exception.ErrorMsg;
import com.jinxu.mes.config.InterlockProperties;
import com.jinxu.mes.dto.OrderReportCreateDTO;
import com.jinxu.mes.dto.PdaReportDTO;
import com.jinxu.mes.dto.PdaStockDTO;
import com.jinxu.mes.dto.StockInCreateDTO;
import com.jinxu.mes.dto.StockInItemDTO;
import com.jinxu.mes.dto.StockOutCreateDTO;
import com.jinxu.mes.dto.StockOutItemDTO;
import com.jinxu.mes.entity.MaterialDO;
import com.jinxu.mes.entity.OrderTaskDO;
import com.jinxu.mes.entity.ProductionOrderDO;
import com.jinxu.mes.entity.UserDO;
import com.jinxu.mes.entity.WarehouseDO;
import com.jinxu.mes.enums.FlowActionEnum;
import com.jinxu.mes.enums.FlowBizTypeEnum;
import com.jinxu.mes.mapper.MaterialMapper;
import com.jinxu.mes.mapper.OrderTaskMapper;
import com.jinxu.mes.mapper.ProductionOrderMapper;
import com.jinxu.mes.mapper.UserMapper;
import com.jinxu.mes.mapper.WarehouseMapper;
import com.jinxu.mes.tenant.TenantContext;
import com.jinxu.mes.vo.OrderReportVO;
import com.jinxu.mes.vo.PdaResolveVO;
import com.jinxu.mes.vo.PdaTaskVO;
import com.jinxu.mes.vo.StockInVO;
import com.jinxu.mes.vo.StockOutVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * ★ PDA 扫码服务（手持终端 / H5 薄适配层）
 * <p>只做扫码解析与参数转译，所有业务写操作一律复用既有 Service：
 * 报工走 {@link OrderReportService#create}，出入库走 {@link StockInService} / {@link StockOutService}，
 * 不重复实现库存扣减与数量累加逻辑。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PdaService {

    private final OrderReportService orderReportService;
    private final StockInService stockInService;
    private final StockOutService stockOutService;
    private final ProductionOrderMapper orderMapper;
    private final OrderTaskMapper orderTaskMapper;
    private final MaterialMapper materialMapper;
    private final UserMapper userMapper;
    private final WarehouseMapper warehouseMapper;
    private final JdbcTemplate jdbcTemplate;
    private final InterlockProperties interlockProperties;
    private final FlowLogService flowLogService;

    /** 条码类型 */
    private static final String TYPE_ORDER = "ORDER";
    private static final String TYPE_MATERIAL = "MATERIAL";
    private static final String TYPE_LOCATION = "LOCATION";
    private static final String TYPE_WAREHOUSE = "WAREHOUSE";

    /** 前缀（大小写不敏感） */
    private static final String PREFIX_ORDER = "PO";
    private static final String PREFIX_MATERIAL = "MT";
    private static final String PREFIX_LOCATION = "LOC";
    private static final String PREFIX_WAREHOUSE = "WH";

    /** 任务状态 */
    private static final int TASK_STATUS_RECEIVED = 1;
    private static final int TASK_STATUS_PROCESSING = 2;
    private static final int TASK_STATUS_DONE = 4;

    // ==================== 扫码解析 ====================

    /**
     * 解析扫码内容。
     * <p>带前缀（PO/MT/LOC/WH，大小写不敏感）时按类型精确匹配；无（可识别）前缀时按
     * PO → MT → LOC → WH 顺序依次尝试；全部匹配不到抛 {@link ErrorMsg#pdaCodeUnrecognized}。</p>
     *
     * @param code 扫码内容
     * @return 解析结果
     */
    public PdaResolveVO resolve(String code) {
        if (code == null || code.isBlank()) {
            throw new BizException(ErrorMsg.PDA_CODE_REQUIRED);
        }
        String raw = code.trim();
        String prefix = null;
        String value = raw;
        int idx = raw.indexOf(':');
        if (idx > 0) {
            prefix = raw.substring(0, idx).trim().toUpperCase();
            value = raw.substring(idx + 1).trim();
        }

        if (PREFIX_ORDER.equals(prefix)) {
            return require(resolveOrder(value), code);
        }
        if (PREFIX_MATERIAL.equals(prefix)) {
            return require(resolveMaterial(value), code);
        }
        if (PREFIX_LOCATION.equals(prefix)) {
            return require(resolveLocation(value), code);
        }
        if (PREFIX_WAREHOUSE.equals(prefix)) {
            return require(resolveWarehouse(value), code);
        }

        // 无前缀：按 PO → MT → LOC → WH 顺序依次尝试
        PdaResolveVO vo = resolveOrder(value);
        if (vo == null) vo = resolveMaterial(value);
        if (vo == null) vo = resolveLocation(value);
        if (vo == null) vo = resolveWarehouse(value);
        return require(vo, code);
    }

    // ==================== 待办任务 ====================

    /**
     * 我的待办任务（按人为主 + 无主任务可领取）。
     * <p>返回两段合并列表：</p>
     * <ul>
     *   <li>「我的任务」：{@code assignee_id=当前用户}，待接收/进行中，{@code owned=true}；</li>
     *   <li>「可领取任务」：{@code assignee_id 为空} 且待接收、前道未阻塞，{@code claimable=true}。</li>
     * </ul>
     * <p>已移除旧版「本人无任务即回退展示全厂全部未完成任务」的降级策略：该策略会让工人看到
     * 不属于自己的任务却无法开工（归属校验会拦截），造成"看到≠能接"的误导。现在无主任务
     * 进入明确的「可领取」池，由工人主动领取后再开工报工，责任落到人。</p>
     *
     * @return 待办 + 可领取任务列表
     */
    public List<PdaTaskVO> myTasks() {
        Long tenantId = TenantContext.getTenantId();
        Long userId = currentUserId();

        // 1) 派给我的任务：待接收 / 进行中
        List<OrderTaskDO> mine = userId == null ? Collections.emptyList()
                : orderTaskMapper.selectList(new QueryWrapper<OrderTaskDO>()
                        .eq("tenant_id", tenantId)
                        .eq("assignee_id", userId)
                        .in("status", TASK_STATUS_RECEIVED, TASK_STATUS_PROCESSING)
                        .orderByAsc("route_seq_no"));

        // 2) 可领取任务：无主 + 待接收（前道联锁在下方过滤，避免"领了也开不了工"）
        List<OrderTaskDO> unowned = orderTaskMapper.selectList(new QueryWrapper<OrderTaskDO>()
                .eq("tenant_id", tenantId)
                .isNull("assignee_id")
                .eq("status", TASK_STATUS_RECEIVED)
                .orderByAsc("route_seq_no"));

        // 合并批量预取前道，避免逐条查询
        List<OrderTaskDO> all = new ArrayList<>(mine);
        all.addAll(unowned);
        Map<Long, List<OrderTaskDO>> unfinishedByOrder = loadUnfinishedNavTasks(all);
        boolean canForceStart = isForceStartPermitted();

        List<PdaTaskVO> result = new ArrayList<>(all.size());
        // 我的任务：全部返回（被前道阻塞由 interlockBlocked 提示，已开工的不再标记阻塞）
        for (OrderTaskDO task : mine) {
            PdaTaskVO vo = toTaskVO(task);
            boolean pending = task.getStatus() != null && task.getStatus() == TASK_STATUS_RECEIVED;
            OrderTaskDO blocked = pending
                    ? resolveBlockedPrev(task, unfinishedByOrder.get(task.getOrderId()))
                    : null;
            fillInterlock(vo, blocked, canForceStart);
            result.add(vo);
        }
        // 可领取任务：仅返回未被前道阻塞的
        for (OrderTaskDO task : unowned) {
            OrderTaskDO blocked = resolveBlockedPrev(task, unfinishedByOrder.get(task.getOrderId()));
            if (blocked != null) {
                continue;
            }
            PdaTaskVO vo = toTaskVO(task);
            vo.setClaimable(userId != null);
            fillInterlock(vo, null, canForceStart);
            result.add(vo);
        }
        return result;
    }

    /**
     * 领取任务：把「无主 + 待接收」的任务原子领取到当前用户。
     * <p>多人并发领取同一任务时，仅第一人成功（条件更新保证），其余抛「已被他人领取」，
     * 避免同一任务被多人重复报工导致计件工资重复统计。</p>
     *
     * @param taskId 派工任务ID
     * @return 领取后的任务视图（owned=true）
     */
    @Transactional
    public PdaTaskVO claimTask(Long taskId) {
        Long tenantId = TenantContext.getTenantId();
        Long userId = currentUserId();
        if (userId == null) {
            throw new BizException(ErrorMsg.PDA_TASK_NOT_MINE);
        }
        OrderTaskDO task = orderTaskMapper.selectById(taskId);
        if (task == null || !tenantId.equals(task.getTenantId())) {
            throw new NotFoundException(ErrorMsg.PDA_TASK_NOT_FOUND);
        }
        if (task.getAssigneeId() != null) {
            throw new BizException(task.getAssigneeId().equals(userId)
                    ? ErrorMsg.PDA_TASK_NOT_CLAIMABLE : ErrorMsg.PDA_TASK_CLAIM_CONFLICT);
        }
        if (task.getStatus() == null || task.getStatus() != TASK_STATUS_RECEIVED) {
            throw new BizException(ErrorMsg.PDA_TASK_NOT_CLAIMABLE);
        }
        // 前道未完工的任务不允许领取（领了也开不了工）
        checkPrevProcessInterlock(task, false, null);

        // 原子领取：仅当 assignee_id 仍为空且状态仍为待接收时生效
        int affected = orderTaskMapper.update(null, new UpdateWrapper<OrderTaskDO>()
                .eq("id", taskId)
                .eq("tenant_id", tenantId)
                .isNull("assignee_id")
                .eq("status", TASK_STATUS_RECEIVED)
                .set("assignee_id", userId));
        if (affected == 0) {
            throw new BizException(ErrorMsg.PDA_TASK_CLAIM_CONFLICT);
        }

        OrderTaskDO claimed = orderTaskMapper.selectById(taskId);
        ProductionOrderDO order = orderMapper.selectById(claimed.getOrderId());
        flowLogService.recordAction(FlowBizTypeEnum.ORDER_TASK, taskId,
                order == null ? null : order.getOrderNo(), FlowActionEnum.DISPATCH,
                "领取任务：" + claimed.getProcessNameSnapshot());
        log.info("[PDA] 任务领取 userId={} taskId={} 工序={}", userId, taskId, claimed.getProcessNameSnapshot());

        PdaTaskVO vo = toTaskVO(claimed);
        vo.setClaimable(false);
        fillInterlock(vo, null, isForceStartPermitted());
        return vo;
    }

    /**
     * 开工：状态 1(待接收) → 2(进行中)，写实际开始时间。
     * <p>开工前校验前道工序完工联锁；被拦截时尚未修改任何状态，数据无副作用。</p>
     *
     * @param taskId      派工任务ID
     * @param force       是否强制开工（越过前道联锁）
     * @param forceReason 强制开工原因（force=true 时必填）
     * @return 更新后的任务
     */
    @Transactional
    public PdaTaskVO startTask(Long taskId, boolean force, String forceReason) {
        OrderTaskDO task = loadMyTask(taskId);
        // 幂等：已在「进行中」说明本次开工已生效（网络重试 / 离线补传），直接返回当前任务
        if (task.getStatus() != null && task.getStatus() == TASK_STATUS_PROCESSING) {
            PdaTaskVO started = toTaskVO(task);
            fillInterlock(started, null, isForceStartPermitted());
            return started;
        }
        if (task.getStatus() == null || task.getStatus() != TASK_STATUS_RECEIVED) {
            throw new BizException(ErrorMsg.PDA_TASK_NOT_STARTABLE);
        }
        // ★ 前道工序完工联锁校验：被拦截时状态尚未变更，事务无需回滚业务数据
        checkPrevProcessInterlock(task, force, forceReason);

        task.setStatus(TASK_STATUS_PROCESSING);
        task.setStartAt(LocalDateTime.now());
        orderTaskMapper.updateById(task);
        // 记录开工日志（与业务同一事务）；强制开工时写明原因
        String startContent = null;
        if (force) {
            String reason = task.getForceStartReason() != null ? task.getForceStartReason() : forceReason;
            startContent = "强制开工，原因：" + (reason == null ? "" : reason);
        }
        flowLogService.recordStatus(FlowBizTypeEnum.ORDER_TASK, task.getId(), null,
                FlowActionEnum.START, TASK_STATUS_RECEIVED, TASK_STATUS_PROCESSING, startContent);
        log.info("PDA 开工: task={}, orderId={}, 强制={}", task.getId(), task.getOrderId(), force);

        PdaTaskVO vo = toTaskVO(task);
        fillInterlock(vo, null, isForceStartPermitted());
        return vo;
    }

    /**
     * 完工：校验归属与状态后条件更新任务状态，并复用 {@link OrderReportService} 累加数量。
     * <p>先报工后置完工状态：报工要求任务仍处于「进行中」，并发完工时条件更新只有一方能成功。</p>
     *
     * @param taskId 派工任务ID
     * @param dto    数量（finishQty 必填，code 可空）
     * @return 报工结果
     */
    @Transactional
    public OrderReportVO finishTask(Long taskId, PdaReportDTO dto) {
        // 幂等：离线补传 / 网络重试的完工请求，若报工已入账则直接返回原结果，不再校验任务状态
        OrderReportVO replayed = orderReportService.findByIdempotentKey(dto.getRequestId());
        if (replayed != null) {
            log.info("PDA 完工幂等命中: requestId={}, reportId={}", dto.getRequestId(), replayed.getId());
            return replayed;
        }
        OrderTaskDO task = loadMyTask(taskId);
        if (task.getStatus() == null || task.getStatus() != TASK_STATUS_PROCESSING) {
            throw new BizException(ErrorMsg.PDA_TASK_NOT_FINISHABLE);
        }
        BigDecimal finishQty = dto.getFinishQty();
        if (finishQty == null || finishQty.compareTo(BigDecimal.ZERO) < 0) {
            throw new BizException(ErrorMsg.QUALIFIED_QTY_INVALID);
        }

        // 复用报工服务：写报工记录 + 累加任务/工单数量
        OrderReportCreateDTO report = new OrderReportCreateDTO();
        report.setOrderId(task.getOrderId());
        report.setTaskId(task.getId());
        report.setFinishQty(finishQty);
        report.setDefectQty(dto.getDefectQty());
        report.setReworkQty(dto.getReworkQty());
        report.setDefectReasonId(dto.getDefectReasonId());
        report.setDefectDesc(dto.getDefectDesc());
        report.setDurationMin(toDurationMin(dto.getWorkHours()));
        report.setRequestId(dto.getRequestId());
        log.info("PDA 完工报工: task={}, orderId={}", task.getId(), task.getOrderId());
        OrderReportVO vo = orderReportService.create(report);

        // 完工：条件更新任务状态（仅「进行中」可完工，数量累加由 OrderReportService 负责）
        int affected = jdbcTemplate.update(
                "UPDATE t_order_task SET status = ?, end_at = now(), updated_at = now() " +
                        "WHERE id = ? AND status = ? AND is_deleted = false",
                TASK_STATUS_DONE, taskId, TASK_STATUS_PROCESSING);
        if (affected == 0) {
            throw new BizException(ErrorMsg.PDA_TASK_STATUS_CHANGED);
        }
        // 记录完工日志（与业务同一事务）；报工记录由 OrderReportService 另行留痕
        flowLogService.recordStatus(FlowBizTypeEnum.ORDER_TASK, task.getId(), null,
                FlowActionEnum.FINISH, TASK_STATUS_PROCESSING, TASK_STATUS_DONE,
                "完工数量=" + finishQty + "，不良数量="
                        + (dto.getDefectQty() == null ? BigDecimal.ZERO : dto.getDefectQty()));
        return vo;
    }

    /**
     * 扫码报工：扫码内容必须解析为工单。
     *
     * @param dto 扫码报工请求
     * @return 报工结果
     */
    @Transactional
    public OrderReportVO report(PdaReportDTO dto) {
        PdaResolveVO resolved = resolve(dto.getCode());
        if (!TYPE_ORDER.equals(resolved.getCodeType())) {
            throw new BizException(ErrorMsg.pdaCodeUnrecognized(dto.getCode()));
        }
        BigDecimal finishQty = dto.getFinishQty();
        if (finishQty == null || finishQty.compareTo(BigDecimal.ZERO) < 0) {
            throw new BizException(ErrorMsg.QUALIFIED_QTY_INVALID);
        }
        // 责任到人：扫码报工必须绑定「本人已领取/已开工」的任务，禁止对他人/无主任务报工，
        // 否则可代报、重复报，导致计件工资归属错误且无法追溯操作工。
        if (dto.getTaskId() == null) {
            throw new BizException(ErrorMsg.PDA_TASK_REQUIRED);
        }
        loadMyTask(dto.getTaskId());

        OrderReportCreateDTO report = new OrderReportCreateDTO();
        report.setOrderId(resolved.getBizId());
        report.setTaskId(dto.getTaskId());
        report.setFinishQty(finishQty);
        report.setDefectQty(dto.getDefectQty());
        report.setReworkQty(dto.getReworkQty());
        report.setDefectReasonId(dto.getDefectReasonId());
        report.setDefectDesc(dto.getDefectDesc());
        report.setDurationMin(toDurationMin(dto.getWorkHours()));
        report.setRequestId(dto.getRequestId());
        return orderReportService.create(report);
    }

    /**
     * 工时（小时）→ 耗时（分钟），保留两位小数
     * <p>报工表按分钟存储耗时（duration_min），前端以小时录入，此处统一换算。</p>
     */
    private BigDecimal toDurationMin(BigDecimal workHours) {
        if (workHours == null) {
            return null;
        }
        return workHours.multiply(BigDecimal.valueOf(60))
                .setScale(2, java.math.RoundingMode.HALF_UP);
    }

    // ==================== 扫码出入库 ====================

    /**
     * 扫码入库：解析物料/仓库编码后复用 {@link StockInService#create}。
     *
     * @param dto 扫码入库请求
     * @return 入库单
     */
    @Transactional
    public StockInVO stockIn(PdaStockDTO dto) {
        MaterialDO material = loadMaterialByCode(dto.getMaterialCode());
        WarehouseDO warehouse = loadWarehouseByCode(dto.getWarehouseCode());

        StockInItemDTO item = new StockInItemDTO();
        item.setMaterialId(material.getId());
        item.setQuantity(dto.getQuantity());
        item.setBatchNo(dto.getBatchNo());
        item.setLocationId(resolveLocationId(dto.getLocCode()));

        StockInCreateDTO in = new StockInCreateDTO();
        in.setWarehouseId(warehouse.getId());
        in.setItems(List.of(item));
        in.setRequestId(dto.getRequestId());
        log.info("PDA 扫码入库: material={}, warehouse={}, qty={}", dto.getMaterialCode(), dto.getWarehouseCode(), dto.getQuantity());
        return stockInService.create(in);
    }

    /**
     * 扫码领料出库：解析物料/仓库编码后复用 {@link StockOutService#create}。
     *
     * @param dto 扫码出库请求
     * @return 领料单
     */
    @Transactional
    public StockOutVO stockOut(PdaStockDTO dto) {
        MaterialDO material = loadMaterialByCode(dto.getMaterialCode());
        WarehouseDO warehouse = loadWarehouseByCode(dto.getWarehouseCode());

        StockOutItemDTO item = new StockOutItemDTO();
        item.setMaterialId(material.getId());
        item.setQuantity(dto.getQuantity());
        item.setBatchNo(dto.getBatchNo());
        item.setLocationId(resolveLocationId(dto.getLocCode()));

        StockOutCreateDTO out = new StockOutCreateDTO();
        out.setWarehouseId(warehouse.getId());
        out.setItems(List.of(item));
        out.setRequestId(dto.getRequestId());
        log.info("PDA 扫码领料: material={}, warehouse={}, qty={}", dto.getMaterialCode(), dto.getWarehouseCode(), dto.getQuantity());
        return stockOutService.create(out);
    }

    // ==================== 二维码 ====================

    /**
     * 生成工单二维码内容（纯字符串，不依赖二维码库）。
     *
     * @param orderId 工单ID
     * @return 形如 "PO:MO-20261110-001" 的码值
     */
    public String orderQrCode(Long orderId) {
        ProductionOrderDO order = orderMapper.selectById(orderId);
        if (order == null || !TenantContext.getTenantId().equals(order.getTenantId())) {
            throw new NotFoundException(ErrorMsg.ORDER_NOT_FOUND);
        }
        return PREFIX_ORDER + ":" + order.getOrderNo();
    }

    // ==================== 私有：解析实现 ====================

    /** 工单：t_production_order.order_no */
    private PdaResolveVO resolveOrder(String value) {
        ProductionOrderDO order = orderMapper.selectOne(new QueryWrapper<ProductionOrderDO>()
                .eq("tenant_id", TenantContext.getTenantId())
                .eq("order_no", value));
        if (order == null) {
            return null;
        }
        PdaResolveVO vo = new PdaResolveVO();
        vo.setCodeType(TYPE_ORDER);
        vo.setBizId(order.getId());
        vo.setBizNo(order.getOrderNo());
        vo.setBizName(order.getProductNameSnapshot());
        Map<String, Object> extra = new HashMap<>();
        extra.put("planQuantity", order.getPlanQuantity());
        extra.put("finishedQty", order.getFinishedQty());
        extra.put("defectQty", order.getDefectQty());
        extra.put("status", order.getStatus());
        vo.setExtra(extra);
        return vo;
    }

    /** 物料：t_material.material_code */
    private PdaResolveVO resolveMaterial(String value) {
        MaterialDO material = materialMapper.selectOne(new QueryWrapper<MaterialDO>()
                .eq("tenant_id", TenantContext.getTenantId())
                .eq("material_code", value));
        if (material == null) {
            return null;
        }
        PdaResolveVO vo = new PdaResolveVO();
        vo.setCodeType(TYPE_MATERIAL);
        vo.setBizId(material.getId());
        vo.setBizNo(material.getMaterialCode());
        vo.setBizName(material.getMaterialName());
        Map<String, Object> extra = new HashMap<>();
        extra.put("unit", material.getUnit());
        extra.put("isPlate", material.getIsPlate());
        vo.setExtra(extra);
        return vo;
    }

    /** 库位：t_location.loc_code（该表无实体/Mapper，直接 JDBC 查询） */
    private PdaResolveVO resolveLocation(String value) {
        Map<String, Object> row = findLocation(value);
        if (row == null) {
            return null;
        }
        PdaResolveVO vo = new PdaResolveVO();
        vo.setCodeType(TYPE_LOCATION);
        vo.setBizId(((Number) row.get("id")).longValue());
        vo.setBizNo((String) row.get("loc_code"));
        vo.setBizName((String) row.get("loc_name"));
        Map<String, Object> extra = new HashMap<>();
        extra.put("warehouseId", row.get("warehouse_id"));
        vo.setExtra(extra);
        return vo;
    }

    /** 仓库：t_warehouse.warehouse_code */
    private PdaResolveVO resolveWarehouse(String value) {
        WarehouseDO warehouse = warehouseMapper.selectOne(new QueryWrapper<WarehouseDO>()
                .eq("tenant_id", TenantContext.getTenantId())
                .eq("warehouse_code", value));
        if (warehouse == null) {
            return null;
        }
        PdaResolveVO vo = new PdaResolveVO();
        vo.setCodeType(TYPE_WAREHOUSE);
        vo.setBizId(warehouse.getId());
        vo.setBizNo(warehouse.getWarehouseCode());
        vo.setBizName(warehouse.getWarehouseName());
        Map<String, Object> extra = new HashMap<>();
        extra.put("warehouseType", warehouse.getWarehouseType());
        vo.setExtra(extra);
        return vo;
    }

    private PdaResolveVO require(PdaResolveVO vo, String code) {
        if (vo == null) {
            throw new BizException(ErrorMsg.pdaCodeUnrecognized(code));
        }
        return vo;
    }

    private Map<String, Object> findLocation(String locCode) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT id, loc_code, loc_name, warehouse_id FROM t_location WHERE tenant_id = ? AND loc_code = ?",
                TenantContext.getTenantId(), locCode);
        return rows.isEmpty() ? null : rows.get(0);
    }

    /** 库位编码 → 库位ID（编码为空返回 null） */
    private Long resolveLocationId(String locCode) {
        if (locCode == null || locCode.isBlank()) {
            return null;
        }
        Map<String, Object> row = findLocation(locCode.trim());
        if (row == null) {
            throw new BizException(ErrorMsg.pdaCodeUnrecognized(locCode));
        }
        return ((Number) row.get("id")).longValue();
    }

    // ==================== 私有：查询与转换 ====================

    private MaterialDO loadMaterialByCode(String materialCode) {
        MaterialDO material = materialMapper.selectOne(new QueryWrapper<MaterialDO>()
                .eq("tenant_id", TenantContext.getTenantId())
                .eq("material_code", materialCode));
        if (material == null) {
            throw new NotFoundException(ErrorMsg.pdaMaterialNotFound(materialCode));
        }
        return material;
    }

    private WarehouseDO loadWarehouseByCode(String warehouseCode) {
        WarehouseDO warehouse = warehouseMapper.selectOne(new QueryWrapper<WarehouseDO>()
                .eq("tenant_id", TenantContext.getTenantId())
                .eq("warehouse_code", warehouseCode));
        if (warehouse == null) {
            throw new NotFoundException(ErrorMsg.pdaWarehouseNotFound(warehouseCode));
        }
        return warehouse;
    }

    /** 加载派工任务并校验归属：不存在 → 任务不存在；非本人 → 任务不属于当前用户 */
    private OrderTaskDO loadMyTask(Long taskId) {
        Long tenantId = TenantContext.getTenantId();
        OrderTaskDO task = orderTaskMapper.selectById(taskId);
        if (task == null || !tenantId.equals(task.getTenantId())) {
            throw new NotFoundException(ErrorMsg.PDA_TASK_NOT_FOUND);
        }
        Long userId = currentUserId();
        if (userId == null || !userId.equals(task.getAssigneeId())) {
            throw new BizException(ErrorMsg.PDA_TASK_NOT_MINE);
        }
        return task;
    }

    /**
     * 前道工序完工联锁校验。
     * <p>规则：同租户、同工单内，{@code route_seq_no} 小于本任务的任务必须全部完工（status=4）。
     * 存在未完工的前道工序时禁止开工；除非 {@code force=true} 且操作人具备强制开工权限（须填写原因）。
     * 未维护工艺路线（{@code route_seq_no} 为空）的任务不纳入联锁，避免客户未建路线时全流程卡死。
     * 使用「小于」而非「上一道」判定，天然支持同序号的并行工序。</p>
     *
     * @param task        待开工的派工任务
     * @param force       是否强制开工
     * @param forceReason 强制开工原因
     */
    private void checkPrevProcessInterlock(OrderTaskDO task, boolean force, String forceReason) {
        if (task.getRouteSeqNo() == null || !interlockProperties.isEnabled()) {
            return;
        }
        OrderTaskDO blocked = orderTaskMapper.selectOne(new QueryWrapper<OrderTaskDO>()
                .eq("tenant_id", task.getTenantId())
                .eq("order_id", task.getOrderId())
                .lt("route_seq_no", task.getRouteSeqNo())
                .and(w -> w.ne("status", TASK_STATUS_DONE).or().isNull("status"))
                .orderByAsc("route_seq_no")
                .last("limit 1"));
        if (blocked == null) {
            return;
        }
        if (!force) {
            throw new BizException(ErrorMsg.interlockPrevProcessUndone(
                    blocked.getProcessNameSnapshot(), blocked.getRouteSeqNo()));
        }
        if (forceReason == null || forceReason.isBlank()) {
            throw new BizException(ErrorMsg.INTERLOCK_FORCE_REASON_REQUIRED);
        }
        if (!isForceStartPermitted()) {
            throw new BizException(ErrorMsg.INTERLOCK_FORCE_NOT_PERMITTED);
        }
        // 强制开工留痕，便于复盘「谁在绕开系统」
        task.setForceStartReason(forceReason.trim());
        task.setForceStartBy(currentUserId());
        log.warn("强制开工越过前道联锁: orderId={}, taskId={}, 前道={}(seq={}), 操作人={}, 原因={}",
                task.getOrderId(), task.getId(), blocked.getProcessNameSnapshot(),
                blocked.getRouteSeqNo(), currentUserId(), forceReason.trim());
    }

    /**
     * 批量加载待办任务所属工单下「未完工且已排序号」的全部任务，按工单分组。
     * <p>用于一次性计算待办列表的联锁状态，避免逐条任务查询前道工序。</p>
     *
     * @param tasks 待办派工任务
     * @return 工单ID → 未完工任务列表
     */
    private Map<Long, List<OrderTaskDO>> loadUnfinishedNavTasks(List<OrderTaskDO> tasks) {
        Set<Long> orderIds = tasks.stream()
                .map(OrderTaskDO::getOrderId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (orderIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<OrderTaskDO> unfinished = orderTaskMapper.selectList(new QueryWrapper<OrderTaskDO>()
                .eq("tenant_id", TenantContext.getTenantId())
                .in("order_id", orderIds)
                .isNotNull("route_seq_no")
                .and(w -> w.ne("status", TASK_STATUS_DONE).or().isNull("status")));
        return unfinished.stream().collect(Collectors.groupingBy(OrderTaskDO::getOrderId));
    }

    /**
     * 在候选前道任务中，找出序号小于本任务且序号最小的那条（即最先阻塞本任务的前道工序）。
     *
     * @param task       本任务
     * @param unfinished 同工单下未完工且已排序号的任务
     * @return 阻塞本任务的前道工序；未阻塞时返回 null
     */
    private OrderTaskDO resolveBlockedPrev(OrderTaskDO task, List<OrderTaskDO> unfinished) {
        if (task.getRouteSeqNo() == null || unfinished == null || unfinished.isEmpty()) {
            return null;
        }
        OrderTaskDO blocked = null;
        for (OrderTaskDO prev : unfinished) {
            if (Objects.equals(prev.getId(), task.getId())
                    || prev.getRouteSeqNo() == null
                    || prev.getRouteSeqNo() >= task.getRouteSeqNo()) {
                continue;
            }
            if (blocked == null || prev.getRouteSeqNo() < blocked.getRouteSeqNo()) {
                blocked = prev;
            }
        }
        return blocked;
    }

    /**
     * 回填任务的联锁状态与强制开工权限，供 PDA 端置灰与二次确认使用。
     *
     * @param vo            待回填的任务视图
     * @param blocked       阻塞本任务的前道工序（可为 null）
     * @param canForceStart 当前用户是否可强制开工
     */
    private void fillInterlock(PdaTaskVO vo, OrderTaskDO blocked, boolean canForceStart) {
        vo.setInterlockBlocked(blocked != null);
        if (blocked != null) {
            vo.setBlockedPrevProcessName(blocked.getProcessNameSnapshot());
            vo.setBlockedPrevSeqNo(blocked.getRouteSeqNo());
        }
        vo.setCanForceStart(canForceStart);
    }

    /**
     * 当前登录用户是否具备强制开工权限（角色类型命中配置白名单）。
     *
     * @return true=可强制开工
     */
    private boolean isForceStartPermitted() {
        Long userId = currentUserId();
        if (userId == null) {
            return false;
        }
        UserDO user = userMapper.selectById(userId);
        return user != null
                && user.getRoleType() != null
                && interlockProperties.getForceStartRoles().contains(user.getRoleType());
    }

    private PdaTaskVO toTaskVO(OrderTaskDO task) {
        PdaTaskVO vo = new PdaTaskVO();
        vo.setTaskId(task.getId());
        vo.setOrderId(task.getOrderId());
        vo.setProcessName(task.getProcessNameSnapshot());
        vo.setPlanQuantity(task.getPlanQuantity());
        vo.setFinishedQty(task.getFinishedQty());
        vo.setDefectQty(task.getDefectQty());
        vo.setStatus(task.getStatus());
        vo.setStatusName(ErrorMsg.taskStatusName(task.getStatus()));
        vo.setAssigneeId(task.getAssigneeId());
        Long uid = currentUserId();
        vo.setOwned(task.getAssigneeId() != null && task.getAssigneeId().equals(uid));
        vo.setClaimable(task.getAssigneeId() == null);
        if (task.getOrderId() != null) {
            ProductionOrderDO order = orderMapper.selectById(task.getOrderId());
            if (order != null) {
                vo.setOrderNo(order.getOrderNo());
            }
        }
        return vo;
    }

    private Long currentUserId() {
        try {
            return StpUtil.getLoginIdAsLong();
        } catch (Exception e) {
            return null;
        }
    }
}
