package com.jinxu.mes.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jinxu.mes.assembler.QCOrderAssembler;
import com.jinxu.mes.common.exception.BizException;
import com.jinxu.mes.common.exception.NotFoundException;
import com.jinxu.mes.common.exception.ErrorMsg;
import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.dto.NotifySendCmd;
import com.jinxu.mes.dto.QCOrderSaveDTO;
import com.jinxu.mes.entity.ProductionOrderDO;
import com.jinxu.mes.entity.QCOrderDO;
import com.jinxu.mes.entity.UserDO;
import com.jinxu.mes.enums.FlowActionEnum;
import com.jinxu.mes.enums.FlowBizTypeEnum;
import com.jinxu.mes.enums.NotifyBizTypeEnum;
import com.jinxu.mes.enums.NotifyCategoryEnum;
import com.jinxu.mes.enums.NotifyHandleStatusEnum;
import com.jinxu.mes.enums.NotifyLevelEnum;
import com.jinxu.mes.mapper.ProductionOrderMapper;
import com.jinxu.mes.mapper.QCOrderMapper;
import com.jinxu.mes.mapper.UserMapper;
import com.jinxu.mes.tenant.TenantContext;
import com.jinxu.mes.vo.QCOrderVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 质检单服务
 */
@Service
@RequiredArgsConstructor
public class QCOrderService {

    /** 资源名称（错误文案用） */
    private static final String RESOURCE_NAME = "质检单";

    /** 角色编码：工程师 */
    private static final String ROLE_ENGINEER = "ENGINEER";

    /** 路由：质检单 */
    private static final String ROUTE_QC = "/quality/qc";

    /** 去重键前缀：质检单待判定（不带日期，办结前一直挂） */
    private static final String DEDUP_QC_JUDGE = "TODO:QC_JUDGE:";

    private final QCOrderMapper qcOrderMapper;
    private final ProductionOrderMapper productionOrderMapper;
    private final UserMapper userMapper;
    private final QCOrderAssembler qcOrderAssembler;
    private final FlowLogService flowLogService;
    private final NotifyService notifyService;

    /**
     * 分页查询（按质检单号模糊匹配，租户隔离，id 倒序）
     */
    public PageResult<QCOrderVO> page(long page, long pageSize, String keyword) {
        QueryWrapper<QCOrderDO> qw = new QueryWrapper<>();
        qw.eq("tenant_id", TenantContext.getTenantId());
        if (keyword != null && !keyword.isBlank()) {
            qw.like("qc_no", keyword);
        }
        qw.orderByDesc("id");
        Page<QCOrderDO> p = qcOrderMapper.selectPage(Page.of(page, pageSize), qw);
        List<QCOrderVO> list = qcOrderAssembler.toVOList(p.getRecords());
        fillNames(list);
        return PageResult.of(list, p.getTotal(), page, pageSize);
    }

    /**
     * 详情（跨租户不可见）
     */
    public QCOrderVO getById(Long id) {
        QCOrderVO vo = qcOrderAssembler.toVO(loadById(id));
        fillNames(List.of(vo));
        return vo;
    }

    /**
     * 新增或更新（工单必须存在；质检单号同租户内唯一）
     */
    @Transactional
    public QCOrderVO save(QCOrderSaveDTO dto) {
        Long tenantId = TenantContext.getTenantId();
        ProductionOrderDO order = productionOrderMapper.selectById(dto.getOrderId());
        if (order == null || !tenantId.equals(order.getTenantId())) {
            throw new NotFoundException(ErrorMsg.basicNotFound("工单"));
        }
        QCOrderDO entity = qcOrderAssembler.toDO(dto);
        if (entity.getId() == null) {
            Long exist = qcOrderMapper.selectCount(new QueryWrapper<QCOrderDO>()
                    .eq("tenant_id", tenantId)
                    .eq("qc_no", entity.getQcNo()));
            if (exist > 0) {
                throw new BizException(400, ErrorMsg.basicCodeExists(RESOURCE_NAME, entity.getQcNo()));
            }
            entity.setTenantId(tenantId);
            qcOrderMapper.insert(entity);
            // 记录质检单新建日志（与业务同一事务），状态取质检结论 result
            flowLogService.recordStatus(FlowBizTypeEnum.QC_ORDER, entity.getId(), entity.getQcNo(),
                    FlowActionEnum.CREATE, null, entity.getResult());
        } else {
            loadById(entity.getId());
            qcOrderMapper.updateById(entity);
        }
        QCOrderDO saved = qcOrderMapper.selectById(entity.getId());
        // 判定待办闭环：未填质检结论即为待判定 → 投递；已填结论 → 办结撤销
        syncJudgeTodo(saved);
        QCOrderVO vo = qcOrderAssembler.toVO(saved);
        fillNames(List.of(vo));
        return vo;
    }

    /**
     * 删除（逻辑删除）
     */
    @Transactional
    public void delete(Long id) {
        QCOrderDO exist = loadById(id);
        qcOrderMapper.deleteById(id);
        // 记录删除日志（与业务同一事务）
        flowLogService.recordAction(FlowBizTypeEnum.QC_ORDER, id, exist.getQcNo(),
                FlowActionEnum.DELETE, "删除质检单");
    }

    // ========= 私有 =========

    /** 加载并校验质检单归属租户 */
    private QCOrderDO loadById(Long id) {
        QCOrderDO d = qcOrderMapper.selectById(id);
        if (d == null || !TenantContext.getTenantId().equals(d.getTenantId())) {
            throw new NotFoundException(ErrorMsg.basicNotFound(RESOURCE_NAME));
        }
        return d;
    }

    /** 批量回填工单号 / 检验员名（展示） */
    private void fillNames(List<QCOrderVO> list) {
        if (list == null || list.isEmpty()) {
            return;
        }
        Long tenantId = TenantContext.getTenantId();
        List<Long> orderIds = new ArrayList<>();
        List<Long> userIds = new ArrayList<>();
        for (QCOrderVO v : list) {
            if (v == null) {
                continue;
            }
            if (v.getOrderId() != null && !orderIds.contains(v.getOrderId())) {
                orderIds.add(v.getOrderId());
            }
            if (v.getInspectorId() != null && !userIds.contains(v.getInspectorId())) {
                userIds.add(v.getInspectorId());
            }
        }
        Map<Long, String> orderNos = new LinkedHashMap<>();
        if (!orderIds.isEmpty()) {
            productionOrderMapper.selectList(new QueryWrapper<ProductionOrderDO>()
                            .eq("tenant_id", tenantId).in("id", orderIds))
                    .forEach(o -> orderNos.put(o.getId(), o.getOrderNo()));
        }
        Map<Long, String> userNames = new LinkedHashMap<>();
        if (!userIds.isEmpty()) {
            userMapper.selectList(new QueryWrapper<UserDO>()
                            .eq("tenant_id", tenantId).in("id", userIds))
                    .forEach(u -> userNames.put(u.getId(), u.getRealName() != null ? u.getRealName() : u.getUsername()));
        }
        for (QCOrderVO v : list) {
            if (v == null) {
                continue;
            }
            v.setOrderNo(orderNos.get(v.getOrderId()));
            v.setInspectorName(userNames.get(v.getInspectorId()));
        }
    }

    /**
     * 同步「质检单待判定」待办：未出质检结论时投递给检验员 + 角色 ENGINEER，出结论后撤销。
     *
     * @param qc 已落库的质检单
     */
    private void syncJudgeTodo(QCOrderDO qc) {
        if (qc == null) {
            return;
        }
        if (qc.getResult() == null) {
            // 待判定：投递待办（检验员可能未指定，sendToUser 内部会跳过 null）
            String title = "质检单待判定";
            String content = "质检单 " + qc.getQcNo() + " 待判定，请及时给出质检结论";
            NotifySendCmd cmd = buildTodo(NotifyLevelEnum.P1, title, content,
                    NotifyBizTypeEnum.QC_ORDER.getCode(), qc.getId(), qc.getQcNo(),
                    ROUTE_QC, DEDUP_QC_JUDGE + qc.getId());
            notifyService.sendToUser(qc.getInspectorId(), cmd);
            notifyService.sendToRole(ROLE_ENGINEER, cmd);
        } else {
            // 已判定 → 办结，关闭待办
            notifyService.revoke(DEDUP_QC_JUDGE + qc.getId());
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
