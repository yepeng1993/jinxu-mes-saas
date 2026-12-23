package com.jinxu.mes.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jinxu.mes.assembler.OutsourcingFeeAssembler;
import com.jinxu.mes.common.exception.BizException;
import com.jinxu.mes.common.exception.NotFoundException;
import com.jinxu.mes.common.exception.ErrorMsg;
import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.common.util.DateUtils;
import com.jinxu.mes.dto.NotifySendCmd;
import com.jinxu.mes.dto.OutsourcingFeeCreateDTO;
import com.jinxu.mes.entity.OutsourcingFeeDO;
import com.jinxu.mes.entity.OutsourcingFeeAllocationDO;
import com.jinxu.mes.entity.ProcessDO;
import com.jinxu.mes.entity.ProductionOrderDO;
import com.jinxu.mes.entity.SupplierDO;
import com.jinxu.mes.enums.FlowActionEnum;
import com.jinxu.mes.enums.FlowBizTypeEnum;
import com.jinxu.mes.enums.NotifyBizTypeEnum;
import com.jinxu.mes.enums.NotifyCategoryEnum;
import com.jinxu.mes.enums.NotifyHandleStatusEnum;
import com.jinxu.mes.enums.NotifyLevelEnum;
import com.jinxu.mes.mapper.OutsourcingFeeAllocationMapper;
import com.jinxu.mes.mapper.OutsourcingFeeMapper;
import com.jinxu.mes.mapper.ProcessMapper;
import com.jinxu.mes.mapper.ProductionOrderMapper;
import com.jinxu.mes.mapper.SupplierMapper;
import com.jinxu.mes.tenant.TenantContext;
import com.jinxu.mes.vo.OutsourcingFeeAllocationVO;
import com.jinxu.mes.vo.OutsourcingFeeVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

/**
 * ★ 外协费用自动分摊服务（核心差异化）
 * 一张费用单按规则自动分摊到各工单，进工单毛利核算
 *
 * 分摊方式:
 *   BY_ORDER  : 按各工单平均（每单权重 1）
 *   BY_QTY    : 按各工单计划数量比例
 *   BY_WEIGHT : 按各工单真实板材重量比例（取自 BOM 板材单张重量汇总）
 *   BY_RETURN_QTY : 按各工单外协回料数量占比
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OutsourcingFeeService {

    /** 角色编码：管理员 */
    private static final String ROLE_ADMIN = "ADMIN";

    /** 路由：外协费用 */
    private static final String ROUTE_OUTSOURCING_FEE = "/outsourcing/fee";

    /** 去重键前缀：外协费用待分摊（不带日期，办结前一直挂） */
    private static final String DEDUP_OUTSOURCING_FEE_SHARE = "TODO:OUTSOURCING_FEE_SHARE:";

    private final OutsourcingFeeMapper feeMapper;
    private final OutsourcingFeeAllocationMapper allocationMapper;
    private final ProductionOrderMapper orderMapper;
    private final SupplierMapper supplierMapper;
    private final ProcessMapper processMapper;
    private final JdbcTemplate jdbcTemplate;
    private final OutsourcingFeeAssembler assembler;
    private final FlowLogService flowLogService;
    private final NotifyService notifyService;

    /**
     * 新增外协费用（提供了工单列表则立即分摊）
     */
    @Transactional
    public OutsourcingFeeVO create(OutsourcingFeeCreateDTO dto) {
        Long tenantId = TenantContext.getTenantId();
        OutsourcingFeeDO fee = assembler.toDO(dto);
        fee.setIsAllocated(false);

        // 生成单号
        fee.setFeeNo(generateFeeNo());
        feeMapper.insert(fee);

        // 单据操作日志：费用单落库成功后记录，与业务同事务
        flowLogService.recordAction(FlowBizTypeEnum.OUTSOURCING_FEE, fee.getId(), fee.getFeeNo(),
                FlowActionEnum.CREATE, "新建外协费用单");

        // 如果提供了工单列表，立即执行分摊（内部会把 is_allocated 置 true 落库）
        if (dto.getOrderIds() != null && !dto.getOrderIds().isEmpty()) {
            doAllocate(fee.getId(), dto.getOrderIds());
        } else {
            // 未提供工单 → 未分摊，投递「待分摊」待办给角色 ADMIN
            sendShareTodo(fee);
        }

        OutsourcingFeeVO vo = assembler.toVO(feeMapper.selectById(fee.getId()));
        assembler.fillNames(List.of(vo), supplierNames(tenantId), processNames(tenantId));
        return vo;
    }

    /**
     * ★ 执行自动分摊
     */
    @Transactional
    public List<OutsourcingFeeAllocationVO> doAllocate(Long feeId, List<Long> orderIds) {
        Long tenantId = TenantContext.getTenantId();
        if (feeId == null) {
            throw new NotFoundException(ErrorMsg.OUTSOURCING_FEE_NOT_FOUND);
        }
        OutsourcingFeeDO fee = getFee(feeId);
        if (orderIds == null || orderIds.isEmpty()) {
            throw new BizException(ErrorMsg.OUTSOURCING_FEE_ORDER_REQUIRED);
        }

        // 校验工单属于当前租户
        List<ProductionOrderDO> orders = orderMapper.selectBatchIds(orderIds);
        List<ProductionOrderDO> valid = orders.stream()
                .filter(o -> o.getTenantId().equals(tenantId))
                .collect(Collectors.toList());

        if (valid.isEmpty()) {
            throw new BizException(ErrorMsg.OUTSOURCING_FEE_NO_VALID_ORDER);
        }

        // 已分摊过的先清掉（重算幂等）
        allocationMapper.delete(
                new QueryWrapper<OutsourcingFeeAllocationDO>().eq("fee_id", fee.getId()));

        // 根据分摊方式计算各工单分摊权重（保持输入顺序，最后一个吃尾差）
        String method = fee.getSettleMethod() != null ? fee.getSettleMethod() : "BY_ORDER";
        BigDecimal totalWeight = BigDecimal.ZERO;
        Map<Long, BigDecimal> weights = new LinkedHashMap<>();

        for (ProductionOrderDO o : valid) {
            BigDecimal w;
            switch (method) {
                case "BY_QTY":
                    w = o.getPlanQuantity();
                    break;
                case "BY_WEIGHT":
                    // ★ 真实重量：BOM 板材单张重量 × 用量
                    w = weightOfOrder(o);
                    if (w.compareTo(BigDecimal.ZERO) <= 0) {
                        w = o.getPlanQuantity();
                        log.warn("工单 {} 无法从 BOM 计算板材重量，兜底用 plan_quantity={} 作权重（请检查是否已配置 BOM/板材）",
                                o.getOrderNo(), w);
                    }
                    break;
                case "BY_RETURN_QTY":
                    // ★ 按回料数量占比：t_outsourcing_return_item.quantity 经回料单 order_id 汇总
                    w = returnQtyOfOrder(o.getId());
                    break;
                default: // BY_ORDER
                    w = BigDecimal.ONE; // 平均分摊
            }
            if (w == null) w = BigDecimal.ZERO;
            weights.put(o.getId(), w);
            totalWeight = totalWeight.add(w);
        }

        // 分摊：ratio 保留 6 位，amount 保留 2 位，最后一个吃尾差保证 Σamount == total_amount
        BigDecimal remaining = fee.getTotalAmount();
        List<OutsourcingFeeAllocationDO> allocs = new ArrayList<>();
        int i = 0;
        int size = weights.size();

        for (Map.Entry<Long, BigDecimal> e : weights.entrySet()) {
            BigDecimal ratio = BigDecimal.ZERO;
            BigDecimal amount = BigDecimal.ZERO;
            if (totalWeight.compareTo(BigDecimal.ZERO) > 0) {
                ratio = e.getValue().divide(totalWeight, 6, RoundingMode.HALF_UP);
                amount = fee.getTotalAmount().multiply(ratio)
                        .setScale(2, RoundingMode.HALF_UP);
            }
            // 最后一个吃余数
            if (i == size - 1) {
                amount = remaining;
            }
            remaining = remaining.subtract(amount);

            OutsourcingFeeAllocationDO a = new OutsourcingFeeAllocationDO();
            a.setTenantId(tenantId);
            a.setFeeId(fee.getId());
            a.setOrderId(e.getKey());
            a.setRatio(ratio);
            a.setAmount(amount);
            allocationMapper.insert(a);
            allocs.add(a);
            i++;
        }

        fee.setIsAllocated(true);
        feeMapper.updateById(fee);

        // 单据操作日志：费用分摊完成落库成功后记录，与业务同事务
        flowLogService.recordAction(FlowBizTypeEnum.OUTSOURCING_FEE, fee.getId(), fee.getFeeNo(),
                FlowActionEnum.ALLOCATE,
                "费用分摊完成：方式=" + method + "，金额=" + fee.getTotalAmount() + "，工单数=" + size);

        List<OutsourcingFeeAllocationVO> vos = assembler.toAllocationVOList(allocs);
        // 回填工单号便于前端展示
        fillOrderNo(vos);

        log.info("外协费用分摊完成: feeNo={}, method={}, total={}, 工单数={}",
                fee.getFeeNo(), method, fee.getTotalAmount(), size);
        // 分摊完成即办结：关闭「外协费用待分摊」待办
        notifyService.revoke(DEDUP_OUTSOURCING_FEE_SHARE + fee.getId());
        return vos;
    }

    /**
     * ★ BY_WEIGHT 重量口径：工单 BOM 中所有板材物料的 (用量 × 单张重量) 之和
     *
     * 注意：手写 SQL 必须显式带 tenant_id 条件（t_bom 无 is_deleted 列）。
     * 参数顺序：(plan_quantity, tenantId, productId)。
     */
    private BigDecimal weightOfOrder(ProductionOrderDO o) {
        try {
            BigDecimal weight = jdbcTemplate.queryForObject(
                    "SELECT COALESCE(SUM(b.quantity * COALESCE(m.sheet_weight,0)), 0) * ? " +
                            "FROM t_bom b JOIN t_material m ON m.id = b.material_id " +
                            "WHERE b.tenant_id = ? AND b.product_id = ? AND m.is_plate = TRUE " +
                            "AND m.is_deleted = FALSE",
                    BigDecimal.class,
                    o.getPlanQuantity() == null ? BigDecimal.ZERO : o.getPlanQuantity(),
                    TenantContext.getTenantId(),
                    o.getProductId());
            return weight != null ? weight : BigDecimal.ZERO;
        } catch (Exception e) {
            log.warn("计算工单 {} 板材重量失败，兜底 0: {}", o.getOrderNo(), e.getMessage());
            return BigDecimal.ZERO;
        }
    }

    /**
     * ★ BY_RETURN_QTY 回料数量口径：工单下所有有效回料单的明细数量之和
     *
     * 手写 SQL 必须显式带 tenant_id 条件（t_outsourcing_return 有 is_deleted 列）。
     * 参数顺序：(tenantId, orderId)。
     */
    private BigDecimal returnQtyOfOrder(Long orderId) {
        try {
            BigDecimal qty = jdbcTemplate.queryForObject(
                    "SELECT COALESCE(SUM(ri.quantity), 0) " +
                            "FROM t_outsourcing_return_item ri " +
                            "JOIN t_outsourcing_return r ON r.id = ri.return_id " +
                            "WHERE r.tenant_id = ? AND r.order_id = ? AND r.status = 2 AND r.is_deleted = FALSE",
                    BigDecimal.class,
                    TenantContext.getTenantId(),
                    orderId);
            return qty != null ? qty : BigDecimal.ZERO;
        } catch (Exception e) {
            log.warn("计算工单 {} 回料数量失败，兜底 0: {}", orderId, e.getMessage());
            return BigDecimal.ZERO;
        }
    }

    /**
     * 分页查询外协费用单
     */
    public PageResult<OutsourcingFeeVO> page(long page, long pageSize) {
        Long tenantId = TenantContext.getTenantId();
        QueryWrapper<OutsourcingFeeDO> qw = new QueryWrapper<>();
        qw.eq("tenant_id", tenantId);
        qw.orderByDesc("created_at");
        Page<OutsourcingFeeDO> p = feeMapper.selectPage(Page.of(page, pageSize), qw);

        // 转 VO 并回填供应商 / 工序名称
        List<OutsourcingFeeVO> vos = assembler.toVOList(p.getRecords());
        assembler.fillNames(vos, supplierNames(tenantId), processNames(tenantId));
        return PageResult.of(vos, p.getTotal(), page, pageSize);
    }

    /**
     * 按 ID 查询费用单（校验租户归属）
     */
    public OutsourcingFeeDO getFee(Long feeId) {
        OutsourcingFeeDO fee = feeMapper.selectById(feeId);
        if (fee == null || !fee.getTenantId().equals(TenantContext.getTenantId())) {
            throw new NotFoundException(ErrorMsg.OUTSOURCING_FEE_NOT_FOUND_FULL);
        }
        return fee;
    }

    /**
     * 查询某张费用单的分摊明细（含工单号）
     */
    public List<OutsourcingFeeAllocationVO> listAllocation(Long feeId) {
        List<OutsourcingFeeAllocationDO> list = allocationMapper.selectList(
                new QueryWrapper<OutsourcingFeeAllocationDO>()
                        .eq("tenant_id", TenantContext.getTenantId())
                        .eq("fee_id", feeId));
        List<OutsourcingFeeAllocationVO> vos = assembler.toAllocationVOList(list);
        fillOrderNo(vos);
        return vos;
    }

    /**
     * 查询某工单已分摊的外协费用（毛利核算用）
     */
    public List<OutsourcingFeeAllocationVO> listByOrder(Long orderId) {
        List<OutsourcingFeeAllocationDO> list = allocationMapper.selectList(
                new QueryWrapper<OutsourcingFeeAllocationDO>()
                        .eq("tenant_id", TenantContext.getTenantId())
                        .eq("order_id", orderId));
        List<OutsourcingFeeAllocationVO> vos = assembler.toAllocationVOList(list);
        fillOrderNo(vos);
        return vos;
    }

    // ========= 私有 =========

    /** 批量回填分摊记录里的工单号 */
    private void fillOrderNo(List<OutsourcingFeeAllocationVO> allocs) {
        if (allocs == null || allocs.isEmpty()) return;
        Set<Long> orderIds = allocs.stream()
                .map(OutsourcingFeeAllocationVO::getOrderId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (orderIds.isEmpty()) return;
        Map<Long, String> orderNos = orderMapper.selectBatchIds(orderIds).stream()
                .collect(Collectors.toMap(ProductionOrderDO::getId, ProductionOrderDO::getOrderNo, (a, b) -> a));
        assembler.fillOrderNo(allocs, orderNos);
    }

    private Map<Long, String> supplierNames(Long tenantId) {
        return supplierMapper.selectList(
                        new QueryWrapper<SupplierDO>().eq("tenant_id", tenantId)).stream()
                .collect(Collectors.toMap(SupplierDO::getId, SupplierDO::getSupplierName, (a, b) -> a));
    }

    private Map<Long, String> processNames(Long tenantId) {
        return processMapper.selectList(
                        new QueryWrapper<ProcessDO>().eq("tenant_id", tenantId)).stream()
                .collect(Collectors.toMap(ProcessDO::getId, ProcessDO::getProcessName, (a, b) -> a));
    }

    private String generateFeeNo() {
        String prefix = "OF";
        String date = DateUtils.todayCompact();
        return prefix + date + UUID.randomUUID().toString().substring(0, 4).toUpperCase();
    }

    /**
     * 投递「外协费用待分摊」待办：角色 ADMIN，P1。
     *
     * @param fee 已登记且尚未分摊的费用单
     */
    private void sendShareTodo(OutsourcingFeeDO fee) {
        String title = "外协费用待分摊";
        String content = "外协费用单 " + fee.getFeeNo() + " 尚未分摊到工单，请及时处理";
        NotifySendCmd cmd = buildTodo(NotifyLevelEnum.P1, title, content,
                NotifyBizTypeEnum.OUTSOURCING_FEE.getCode(), fee.getId(), fee.getFeeNo(),
                ROUTE_OUTSOURCING_FEE, DEDUP_OUTSOURCING_FEE_SHARE + fee.getId());
        notifyService.sendToRole(ROLE_ADMIN, cmd);
    }

    /** 组装待办投递命令（分类固定 TODO，处理状态固定 PENDING，冲突合并刷新） */
    private NotifySendCmd buildTodo(NotifyLevelEnum level, String title, String content, String bizType,
                                    Long bizId, String bizNo, String route, String dedupKey) {
        return NotifySendCmd.builder()
                .category(NotifyCategoryEnum.TODO)
                .level(level)
                .title(title)
                .content(content)
                .bizType(bizType)
                .bizId(bizId)
                .bizNo(bizNo)
                .route(route)
                .dedupKey(dedupKey)
                .handleStatus(NotifyHandleStatusEnum.PENDING)
                .mergeOnConflict(true)
                .build();
    }
}
