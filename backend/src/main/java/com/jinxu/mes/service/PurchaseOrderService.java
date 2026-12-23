package com.jinxu.mes.service;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jinxu.mes.assembler.PurchaseOrderAssembler;
import com.jinxu.mes.common.exception.BizException;
import com.jinxu.mes.common.exception.NotFoundException;
import com.jinxu.mes.common.exception.ErrorMsg;
import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.dto.NotifySendCmd;
import com.jinxu.mes.dto.PurchaseOrderSaveDTO;
import com.jinxu.mes.entity.PurchaseOrderDO;
import com.jinxu.mes.entity.PurchaseOrderItemDO;
import com.jinxu.mes.enums.FlowActionEnum;
import com.jinxu.mes.enums.FlowBizTypeEnum;
import com.jinxu.mes.enums.NotifyBizTypeEnum;
import com.jinxu.mes.enums.NotifyCategoryEnum;
import com.jinxu.mes.enums.NotifyHandleStatusEnum;
import com.jinxu.mes.enums.NotifyLevelEnum;
import com.jinxu.mes.mapper.PurchaseOrderItemMapper;
import com.jinxu.mes.mapper.PurchaseOrderMapper;
import com.jinxu.mes.tenant.TenantContext;
import com.jinxu.mes.vo.OrderOptionVO;
import com.jinxu.mes.vo.PurchaseOrderVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 采购订单服务（单据头 + 明细行 主子单 CRUD）
 * <p>总金额由明细 quantity × unitPrice 汇总；编号同租户唯一；租户隔离由 tenant_id 保证。</p>
 */
@Service
@RequiredArgsConstructor
public class PurchaseOrderService {

    /** 资源名（用于统一文案） */
    private static final String RESOURCE = "采购订单";
    /** 编号列名 */
    private static final String CODE_COLUMN = "order_no";

    /** 订单状态：待审核（草稿） */
    private static final int STATUS_DRAFT = 1;

    /** 角色编码：管理员 */
    private static final String ROLE_ADMIN = "ADMIN";

    /** 角色编码：老板 */
    private static final String ROLE_BOSS = "BOSS";

    /** 路由：采购订单 */
    private static final String ROUTE_PURCHASE_ORDER = "/purchase/order";

    /** 去重键前缀：采购订单待审核（不带日期，办结前一直挂） */
    private static final String DEDUP_PURCHASE_ORDER_AUDIT = "TODO:PURCHASE_ORDER_AUDIT:";

    private final PurchaseOrderMapper purchaseOrderMapper;
    private final PurchaseOrderItemMapper purchaseOrderItemMapper;
    private final PurchaseOrderAssembler purchaseOrderAssembler;
    private final FlowLogService flowLogService;
    private final NotifyService notifyService;

    /**
     * 分页查询（支持编号模糊 + 状态精确筛选）
     */
    public PageResult<PurchaseOrderVO> page(long page, long pageSize, String keyword, Integer status) {
        QueryWrapper<PurchaseOrderDO> qw = new QueryWrapper<>();
        // 多租户隔离
        qw.eq("tenant_id", TenantContext.getTenantId());
        if (keyword != null && !keyword.isBlank()) {
            qw.like(CODE_COLUMN, keyword);
        }
        if (status != null) {
            qw.eq("status", status);
        }
        qw.orderByDesc("id");
        Page<PurchaseOrderDO> p = purchaseOrderMapper.selectPage(Page.of(page, pageSize), qw);
        List<PurchaseOrderVO> vos = new ArrayList<>();
        for (PurchaseOrderDO po : p.getRecords()) {
            vos.add(purchaseOrderAssembler.toVO(po, null));
        }
        return PageResult.of(vos, p.getTotal(), page, pageSize);
    }

    /**
     * 详情（含明细），跨租户按不存在处理
     */
    public PurchaseOrderVO getById(Long id) {
        PurchaseOrderDO po = getOwned(id);
        return purchaseOrderAssembler.toVO(po, listItems(id));
    }

    /**
     * 下拉选项（当前租户未删除的采购订单）
     */
    public List<OrderOptionVO> options() {
        QueryWrapper<PurchaseOrderDO> qw = new QueryWrapper<>();
        qw.eq("tenant_id", TenantContext.getTenantId()).orderByDesc("id");
        List<OrderOptionVO> options = new ArrayList<>();
        for (PurchaseOrderDO po : purchaseOrderMapper.selectList(qw)) {
            OrderOptionVO vo = new OrderOptionVO();
            vo.setId(po.getId());
            vo.setOrderNo(po.getOrderNo());
            options.add(vo);
        }
        return options;
    }

    /**
     * 保存（id 为空=新增；否则=更新）。明细金额后端计算并汇总为单据总金额。
     */
    @Transactional
    public PurchaseOrderVO save(PurchaseOrderSaveDTO dto) {
        Long tenantId = TenantContext.getTenantId();
        PurchaseOrderDO po = purchaseOrderAssembler.toDO(dto);
        List<PurchaseOrderItemDO> items = purchaseOrderAssembler.toItemDOList(dto.getItems());
        // 逐行计算金额并汇总总额
        BigDecimal total = BigDecimal.ZERO;
        for (PurchaseOrderItemDO it : items) {
            BigDecimal amount = nvl(it.getQuantity()).multiply(nvl(it.getUnitPrice()));
            it.setAmount(amount);
            total = total.add(amount);
        }
        po.setTotalAmount(total);

        // 是否新增：id 为空视为新建，用于区分操作日志动作
        boolean isNew = po.getId() == null;
        // 变更前状态：更新时取原单据状态，新增为 null
        Integer fromStatus = null;
        if (isNew) {
            checkCodeUnique(tenantId, po.getOrderNo(), null);
            po.setTenantId(tenantId);
            if (po.getStatus() == null) {
                po.setStatus(1);
            }
            po.setCreatedBy(currentUserId());
            purchaseOrderMapper.insert(po);
            insertItems(po.getId(), items);
        } else {
            PurchaseOrderDO exist = getOwned(po.getId());
            fromStatus = exist.getStatus();
            checkCodeUnique(tenantId, po.getOrderNo(), po.getId());
            po.setTenantId(exist.getTenantId());
            purchaseOrderMapper.updateById(po);
            // 明细表无 is_deleted，物理删除旧明细后重插
            purchaseOrderItemMapper.delete(new QueryWrapper<PurchaseOrderItemDO>().eq("order_id", po.getId()));
            insertItems(po.getId(), items);
        }
        // 单据操作日志：落库成功后记录，与业务同事务
        flowLogService.recordStatus(FlowBizTypeEnum.PURCHASE_ORDER, po.getId(), po.getOrderNo(),
                isNew ? FlowActionEnum.CREATE : FlowActionEnum.UPDATE,
                fromStatus, po.getStatus() == null ? fromStatus : po.getStatus());
        // 审核待办闭环：草稿(待审核)态挂待办，流转出草稿态即办结
        syncAuditTodo(po, fromStatus);
        return getById(po.getId());
    }

    /**
     * 删除（逻辑删除单据头 + 物理删除明细）
     */
    @Transactional
    public void delete(Long id) {
        PurchaseOrderDO exist = getOwned(id);
        purchaseOrderMapper.deleteById(id);
        purchaseOrderItemMapper.delete(new QueryWrapper<PurchaseOrderItemDO>().eq("order_id", id));
        // 单据操作日志：删除落库成功后记录，与业务同事务
        flowLogService.recordStatus(FlowBizTypeEnum.PURCHASE_ORDER, id, exist.getOrderNo(),
                FlowActionEnum.DELETE, exist.getStatus(), null);
    }

    // ==================== 私有方法 ====================

    /** 查询明细（按 id 升序） */
    private List<PurchaseOrderItemDO> listItems(Long orderId) {
        return purchaseOrderItemMapper.selectList(new QueryWrapper<PurchaseOrderItemDO>()
                .eq("order_id", orderId).orderByAsc("id"));
    }

    /** 批量写入明细 */
    private void insertItems(Long orderId, List<PurchaseOrderItemDO> items) {
        for (PurchaseOrderItemDO it : items) {
            it.setId(null);
            it.setOrderId(orderId);
            purchaseOrderItemMapper.insert(it);
        }
    }

    /** 按主键查询并校验租户归属，跨租户按不存在处理 */
    private PurchaseOrderDO getOwned(Long id) {
        PurchaseOrderDO po = purchaseOrderMapper.selectById(id);
        if (po == null || !TenantContext.getTenantId().equals(po.getTenantId())) {
            throw new NotFoundException(ErrorMsg.basicNotFound(RESOURCE));
        }
        return po;
    }

    /** 校验同租户内编号唯一（更新时排除自身） */
    private void checkCodeUnique(Long tenantId, String code, Long selfId) {
        QueryWrapper<PurchaseOrderDO> qw = new QueryWrapper<>();
        qw.eq("tenant_id", tenantId).eq(CODE_COLUMN, code);
        if (selfId != null) {
            qw.ne("id", selfId);
        }
        if (purchaseOrderMapper.selectCount(qw) > 0) {
            throw new BizException(400, ErrorMsg.basicCodeExists(RESOURCE, code));
        }
    }

    /** 当前登录用户ID（未登录返回 null） */
    private Long currentUserId() {
        try {
            return StpUtil.getLoginIdAsLong();
        } catch (Exception e) {
            return null;
        }
    }

    private static BigDecimal nvl(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    /**
     * 同步「采购订单待审核」待办：草稿(待审核)态投递给角色 ADMIN + BOSS，流转出草稿态时撤销。
     *
     * @param po         已落库的采购订单
     * @param fromStatus 变更前状态（新增为 null）
     */
    private void syncAuditTodo(PurchaseOrderDO po, Integer fromStatus) {
        // 有效终态：更新时 dto 未传状态则维持原状态不变
        Integer status = po.getStatus() == null ? fromStatus : po.getStatus();
        if (Integer.valueOf(STATUS_DRAFT).equals(status)) {
            // 待审核：投递待办
            String title = "采购订单待审核";
            String content = "采购订单 " + po.getOrderNo() + " 待审核，请及时处理";
            NotifySendCmd cmd = buildTodo(NotifyLevelEnum.P1, title, content,
                    NotifyBizTypeEnum.PURCHASE_ORDER.getCode(), po.getId(), po.getOrderNo(),
                    ROUTE_PURCHASE_ORDER, DEDUP_PURCHASE_ORDER_AUDIT + po.getId());
            notifyService.sendToRole(ROLE_ADMIN, cmd);
            notifyService.sendToRole(ROLE_BOSS, cmd);
        } else if (Integer.valueOf(STATUS_DRAFT).equals(fromStatus)) {
            // 由「待审核」流转出去 → 审核已办结，关闭待办
            notifyService.revoke(DEDUP_PURCHASE_ORDER_AUDIT + po.getId());
        }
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
