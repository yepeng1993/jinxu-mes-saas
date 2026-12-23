package com.jinxu.mes.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jinxu.mes.assembler.DefectRecordAssembler;
import com.jinxu.mes.common.exception.BizException;
import com.jinxu.mes.common.exception.NotFoundException;
import com.jinxu.mes.common.exception.ErrorMsg;
import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.dto.DefectRecordSaveDTO;
import com.jinxu.mes.entity.DefectRecordDO;
import com.jinxu.mes.entity.ProductionOrderDO;
import com.jinxu.mes.entity.QCOrderDO;
import com.jinxu.mes.entity.UserDO;
import com.jinxu.mes.enums.FlowActionEnum;
import com.jinxu.mes.enums.FlowBizTypeEnum;
import com.jinxu.mes.mapper.DefectRecordMapper;
import com.jinxu.mes.mapper.ProductionOrderMapper;
import com.jinxu.mes.mapper.QCOrderMapper;
import com.jinxu.mes.mapper.UserMapper;
import com.jinxu.mes.tenant.TenantContext;
import com.jinxu.mes.vo.DefectRecordVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 不良记录服务
 */
@Service
@RequiredArgsConstructor
public class DefectRecordService {

    /** 资源名称（错误文案用） */
    private static final String RESOURCE_NAME = "不良记录";

    private final DefectRecordMapper defectRecordMapper;
    private final QCOrderMapper qcOrderMapper;
    private final ProductionOrderMapper productionOrderMapper;
    private final UserMapper userMapper;
    private final DefectRecordAssembler defectRecordAssembler;
    private final FlowLogService flowLogService;

    /**
     * 分页查询（按不良描述/批次号/工单号模糊匹配，租户隔离，id 倒序）
     */
    public PageResult<DefectRecordVO> page(long page, long pageSize, String keyword) {
        Long tenantId = TenantContext.getTenantId();
        QueryWrapper<DefectRecordDO> qw = new QueryWrapper<>();
        qw.eq("tenant_id", tenantId);
        if (keyword != null && !keyword.isBlank()) {
            // 工单号不落在不良记录表上：先按编号反查工单 id 再作为过滤条件，
            // 使「不良率超阈值」预警跳转携带的工单号能直接定位到该工单的不良记录
            List<Long> orderIds = orderIdsByNoLike(tenantId, keyword);
            qw.and(w -> {
                w.like("defect_desc", keyword).or().like("batch_no", keyword);
                if (!orderIds.isEmpty()) {
                    w.or().in("order_id", orderIds);
                }
            });
        }
        qw.orderByDesc("id");
        Page<DefectRecordDO> p = defectRecordMapper.selectPage(Page.of(page, pageSize), qw);
        List<DefectRecordVO> list = defectRecordAssembler.toVOList(p.getRecords());
        fillNames(list);
        return PageResult.of(list, p.getTotal(), page, pageSize);
    }

    /** 按工单号模糊反查当前租户的工单 id（供不良记录按工单号过滤） */
    private List<Long> orderIdsByNoLike(Long tenantId, String orderNo) {
        List<ProductionOrderDO> orders = productionOrderMapper.selectList(new QueryWrapper<ProductionOrderDO>()
                .eq("tenant_id", tenantId)
                .like("order_no", orderNo)
                .select("id"));
        List<Long> ids = new ArrayList<>();
        for (ProductionOrderDO order : orders) {
            if (order.getId() != null) {
                ids.add(order.getId());
            }
        }
        return ids;
    }

    /**
     * 详情（跨租户不可见）
     */
    public DefectRecordVO getById(Long id) {
        DefectRecordVO vo = defectRecordAssembler.toVO(loadById(id));
        fillNames(List.of(vo));
        return vo;
    }

    /**
     * 新增或更新
     */
    @Transactional
    public DefectRecordVO save(DefectRecordSaveDTO dto) {
        Long tenantId = TenantContext.getTenantId();
        DefectRecordDO entity = defectRecordAssembler.toDO(dto);
        if (entity.getId() == null) {
            entity.setTenantId(tenantId);
            defectRecordMapper.insert(entity);
        } else {
            loadById(entity.getId());
            defectRecordMapper.updateById(entity);
        }
        DefectRecordVO vo = defectRecordAssembler.toVO(defectRecordMapper.selectById(entity.getId()));
        fillNames(List.of(vo));
        // 单据操作日志：不良记录无状态，用关键动作记录，落库成功后与业务同事务
        flowLogService.recordAction(FlowBizTypeEnum.DEFECT_RECORD, entity.getId(), null,
                entity.getId() == null ? FlowActionEnum.CREATE : FlowActionEnum.UPDATE,
                entity.getId() == null ? "上报不良记录" : "修改不良记录");
        return vo;
    }

    /**
     * 删除（逻辑删除）
     */
    @Transactional
    public void delete(Long id) {
        loadById(id);
        defectRecordMapper.deleteById(id);
        // 单据操作日志：删除落库成功后记录；不良记录无单号，bizNo 传 null，与业务同事务
        flowLogService.recordAction(FlowBizTypeEnum.DEFECT_RECORD, id, null,
                FlowActionEnum.DELETE, "删除不良记录");
    }

    // ========= 私有 =========

    /** 加载并校验不良记录归属租户 */
    private DefectRecordDO loadById(Long id) {
        DefectRecordDO d = defectRecordMapper.selectById(id);
        if (d == null || !TenantContext.getTenantId().equals(d.getTenantId())) {
            throw new NotFoundException(ErrorMsg.basicNotFound(RESOURCE_NAME));
        }
        return d;
    }

    /** 批量回填质检单号 / 工单号 / 上报人名（展示） */
    private void fillNames(List<DefectRecordVO> list) {
        if (list == null || list.isEmpty()) {
            return;
        }
        Long tenantId = TenantContext.getTenantId();
        List<Long> qcIds = new ArrayList<>();
        List<Long> orderIds = new ArrayList<>();
        List<Long> userIds = new ArrayList<>();
        for (DefectRecordVO v : list) {
            if (v == null) {
                continue;
            }
            if (v.getQcOrderId() != null && !qcIds.contains(v.getQcOrderId())) {
                qcIds.add(v.getQcOrderId());
            }
            if (v.getOrderId() != null && !orderIds.contains(v.getOrderId())) {
                orderIds.add(v.getOrderId());
            }
            if (v.getReporterId() != null && !userIds.contains(v.getReporterId())) {
                userIds.add(v.getReporterId());
            }
        }
        Map<Long, String> qcNos = new LinkedHashMap<>();
        if (!qcIds.isEmpty()) {
            qcOrderMapper.selectList(new QueryWrapper<QCOrderDO>()
                            .eq("tenant_id", tenantId).in("id", qcIds))
                    .forEach(q -> qcNos.put(q.getId(), q.getQcNo()));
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
        for (DefectRecordVO v : list) {
            if (v == null) {
                continue;
            }
            v.setQcNo(qcNos.get(v.getQcOrderId()));
            v.setOrderNo(orderNos.get(v.getOrderId()));
            v.setReporterName(userNames.get(v.getReporterId()));
        }
    }
}
