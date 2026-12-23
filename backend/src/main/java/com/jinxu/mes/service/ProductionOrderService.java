package com.jinxu.mes.service;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jinxu.mes.assembler.ProductionOrderAssembler;
import com.jinxu.mes.common.exception.BizException;
import com.jinxu.mes.common.exception.NotFoundException;
import com.jinxu.mes.common.exception.ErrorMsg;
import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.dto.NotifySendCmd;
import com.jinxu.mes.dto.ProductionOrderCompleteDTO;
import com.jinxu.mes.dto.ProductionOrderSaveDTO;
import com.jinxu.mes.entity.OrderTaskDO;
import com.jinxu.mes.entity.ProductDO;
import com.jinxu.mes.entity.ProductionOrderDO;
import com.jinxu.mes.enums.FlowActionEnum;
import com.jinxu.mes.enums.FlowBizTypeEnum;
import com.jinxu.mes.enums.NotifyBizTypeEnum;
import com.jinxu.mes.enums.NotifyCategoryEnum;
import com.jinxu.mes.enums.NotifyHandleStatusEnum;
import com.jinxu.mes.enums.NotifyLevelEnum;
import com.jinxu.mes.mapper.OrderTaskMapper;
import com.jinxu.mes.mapper.ProductMapper;
import com.jinxu.mes.mapper.ProductionOrderMapper;
import com.jinxu.mes.tenant.TenantContext;
import com.jinxu.mes.vo.CompleteResultVO;
import com.jinxu.mes.vo.OrderCostVO;
import com.jinxu.mes.vo.OrderOptionVO;
import com.jinxu.mes.vo.OrderTaskVO;
import com.jinxu.mes.vo.ProductionOrderVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * ★ 工单服务
 * 工单全生命周期：新建 → 开工 → 报工累加 → 完工（并重算工单毛利，闭环 R3）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProductionOrderService {

    private final ProductionOrderMapper orderMapper;
    private final OrderTaskMapper orderTaskMapper;
    private final ProductMapper productMapper;
    private final OrderCostService orderCostService;
    private final ProductionOrderAssembler orderAssembler;
    private final OrderTaskExpansionService orderTaskExpansionService;
    private final FlowLogService flowLogService;
    private final NotifyService notifyService;

    /** 工单号规则：MO-yyyyMMdd-NNN（按租户按天递增） */
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");

    /** 角色编码：工程师 */
    private static final String ROLE_ENGINEER = "ENGINEER";

    /** 角色编码：管理员 */
    private static final String ROLE_ADMIN = "ADMIN";

    /** 路由：生产工单 */
    private static final String ROUTE_ORDER = "/production/order";

    /** 去重键前缀：生产工单待派工（不带日期，办结前一直挂） */
    private static final String DEDUP_ORDER_DISPATCH = "TODO:ORDER_DISPATCH:";

    /**
     * 分页查询：按状态 / 关键字(工单号或产品名)过滤
     */
    public PageResult<ProductionOrderVO> page(long page, long pageSize, Integer status, String keyword) {
        QueryWrapper<ProductionOrderDO> qw = new QueryWrapper<>();
        qw.eq("tenant_id", TenantContext.getTenantId());
        if (status != null) {
            qw.eq("status", status);
        }
        if (keyword != null && !keyword.isBlank()) {
            qw.and(w -> w.like("order_no", keyword).or().like("product_name_snapshot", keyword));
        }
        qw.orderByDesc("created_at");
        Page<ProductionOrderDO> p = orderMapper.selectPage(Page.of(page, pageSize), qw);
        return PageResult.of(orderAssembler.toVOList(p.getRecords()), p.getTotal(), page, pageSize);
    }

    /**
     * 下拉选项查询（轻量，仅返回 id/工单号/产品名快照）
     * <p>
     * 供前端下拉选择器使用，避免按分页接口拉全量造成的静默截断（评审项 C-4）。
     *
     * @return 选项列表（按 id 倒序，最新在前）
     */
    public List<OrderOptionVO> options() {
        QueryWrapper<ProductionOrderDO> qw = new QueryWrapper<>();
        qw.select("id", "order_no", "product_name_snapshot");
        qw.eq("tenant_id", TenantContext.getTenantId());
        qw.orderByDesc("id");
        return orderMapper.selectList(qw).stream().map(o -> {
            OrderOptionVO vo = new OrderOptionVO();
            vo.setId(o.getId());
            vo.setOrderNo(o.getOrderNo());
            vo.setProductNameSnapshot(o.getProductNameSnapshot());
            return vo;
        }).toList();
    }

    /**
     * 详情
     */
    public ProductionOrderVO getById(Long id) {
        return orderAssembler.toVO(loadById(id));
    }

    /**
     * 新建 / 更新工单
     */
    @Transactional
    public ProductionOrderVO save(ProductionOrderSaveDTO dto) {
        ProductionOrderDO order = orderAssembler.toDO(dto);
        Long tenantId = TenantContext.getTenantId();

        // 产品名称快照
        if (order.getProductId() != null) {
            ProductDO product = productMapper.selectById(order.getProductId());
            if (product != null) {
                order.setProductNameSnapshot(product.getProductName());
            }
        }

        if (order.getId() == null) {
            if (order.getOrderNo() == null || order.getOrderNo().isBlank()) {
                order.setOrderNo(generateOrderNo(tenantId));
            }
            if (order.getPlanQuantity() == null) {
                throw new BizException(ErrorMsg.PLAN_QTY_REQUIRED);
            }
            if (order.getFinishedQty() == null) order.setFinishedQty(BigDecimal.ZERO);
            if (order.getDefectQty() == null) order.setDefectQty(BigDecimal.ZERO);
            if (order.getStatus() == null) order.setStatus(1);
            order.setCreatedBy(currentUserId());
            orderMapper.insert(order);
            // 新建后按产品工艺路线自动展开派工任务（无路线则不建任务，0 条）
            orderTaskExpansionService.expandTasks(order);
            // 记录工单新建日志（与业务同一事务）
            flowLogService.recordStatus(FlowBizTypeEnum.PRODUCTION_ORDER, order.getId(), order.getOrderNo(),
                    FlowActionEnum.CREATE, null, order.getStatus());
            // 工单下达后投递「待派工」待办（角色 ENGINEER + ADMIN）
            sendDispatchTodo(order);
        } else {
            // 更新不允许改动工单号
            ProductionOrderDO exist = loadById(order.getId());
            order.setOrderNo(exist.getOrderNo());
            orderMapper.updateById(order);
        }
        return orderAssembler.toVO(orderMapper.selectById(order.getId()));
    }

    /**
     * 开工：1(待开工) → 2(生产中)，写实际开始时间
     */
    @Transactional
    public ProductionOrderVO start(Long id) {
        ProductionOrderDO order = loadById(id);
        if (order.getStatus() == null || order.getStatus() != 1) {
            throw new BizException(ErrorMsg.orderNotStartable(order.getStatus()));
        }
        order.setStatus(2);
        order.setActualStartAt(LocalDateTime.now());
        orderMapper.updateById(order);
        // 记录开工日志（与业务同一事务）
        flowLogService.recordStatus(FlowBizTypeEnum.PRODUCTION_ORDER, order.getId(), order.getOrderNo(),
                FlowActionEnum.START, 1, 2);
        log.info("工单开工: {} -> 生产中", order.getOrderNo());
        // 派工待办办结：工单开工即视为已派工，关闭对应待办
        notifyService.revoke(DEDUP_ORDER_DISPATCH + order.getId());
        return orderAssembler.toVO(order);
    }

    /**
     * 完工：累加 finished_qty / defect_qty，status → 5，写实际结束时间，
     * 随后调用 OrderCostService 重算该工单毛利（R3 闭环）。
     *
     * @return CompleteResultVO(order, cost)
     */
    @Transactional
    public CompleteResultVO complete(Long id, ProductionOrderCompleteDTO dto) {
        ProductionOrderDO order = loadById(id);
        // 变更前状态（用于操作日志留痕）
        Integer fromStatus = order.getStatus();
        BigDecimal addFinish = nvl(dto.getFinishedQty());
        BigDecimal addDefect = nvl(dto.getDefectQty());

        order.setFinishedQty(nvl(order.getFinishedQty()).add(addFinish));
        order.setDefectQty(nvl(order.getDefectQty()).add(addDefect));
        order.setStatus(5);
        order.setActualEndAt(LocalDateTime.now());
        orderMapper.updateById(order);
        // 记录完工日志（与业务同一事务）
        flowLogService.recordStatus(FlowBizTypeEnum.PRODUCTION_ORDER, order.getId(), order.getOrderNo(),
                FlowActionEnum.FINISH, fromStatus, 5);

        // ★ 完工后重算工单毛利（外协分摊 / 人工 / 材料 / 制造费用）
        OrderCostVO cost = orderCostService.calcAndSave(order.getId());

        CompleteResultVO result = new CompleteResultVO();
        result.setOrder(orderAssembler.toVO(order));
        result.setCost(cost);
        log.info("工单完工: {} 完工累计={}, 重算毛利={}", order.getOrderNo(), order.getFinishedQty(), cost.getGrossProfit());
        return result;
    }

    /**
     * 工单下的派工任务
     */
    public List<OrderTaskVO> tasks(Long orderId) {
        loadById(orderId); // 校验工单存在 + 归属租户
        List<OrderTaskDO> tasks = orderTaskMapper.selectList(
                new QueryWrapper<OrderTaskDO>()
                        .eq("tenant_id", TenantContext.getTenantId())
                        .eq("order_id", orderId)
                        .orderByAsc("route_seq_no"));
        return orderAssembler.toTaskVOList(tasks);
    }

    // ========= 私有 =========

    /** 加载并校验工单归属租户，返回 DO（内部使用） */
    private ProductionOrderDO loadById(Long id) {
        ProductionOrderDO o = orderMapper.selectById(id);
        if (o == null || !o.getTenantId().equals(TenantContext.getTenantId())) {
            throw new NotFoundException(ErrorMsg.ORDER_NOT_FOUND);
        }
        return o;
    }

    /**
     * 生成工单号 MO-yyyyMMdd-NNN（按租户按天递增）。
     * <p>既有单号生成机制，对外暴露供销售订单一键生成工单复用，避免各处重复拼字符串。</p>
     *
     * @param tenantId 租户ID
     * @return 新的工单号
     */
    public String generateOrderNo(Long tenantId) {
        String prefix = "MO-" + LocalDate.now().format(DAY) + "-";
        ProductionOrderDO last = orderMapper.selectOne(
                new QueryWrapper<ProductionOrderDO>()
                        .eq("tenant_id", tenantId)
                        .likeRight("order_no", prefix)
                        .orderByDesc("order_no")
                        .last("limit 1"));
        int seq = 1;
        if (last != null && last.getOrderNo() != null && last.getOrderNo().length() > prefix.length()) {
            try {
                seq = Integer.parseInt(last.getOrderNo().substring(prefix.length())) + 1;
            } catch (NumberFormatException ignored) {
                // 保持 seq=1
            }
        }
        return prefix + String.format("%03d", seq);
    }

    private Long currentUserId() {
        try {
            return StpUtil.getLoginIdAsLong();
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 投递「生产工单待派工」待办：角色 ENGINEER + ADMIN，P0。
     *
     * @param order 已下达的工单
     */
    private void sendDispatchTodo(ProductionOrderDO order) {
        String title = "生产工单待派工";
        String content = "工单 " + order.getOrderNo() + " 已下达，请及时派工";
        // 待办类 dedupKey 不带日期，办结前一直挂在铃铛上
        NotifySendCmd cmd = buildTodo(NotifyLevelEnum.P0, title, content,
                NotifyBizTypeEnum.PRODUCTION_ORDER.getCode(), order.getId(), order.getOrderNo(),
                ROUTE_ORDER, DEDUP_ORDER_DISPATCH + order.getId());
        notifyService.sendToRole(ROLE_ENGINEER, cmd);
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

    private BigDecimal nvl(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }
}
