package com.jinxu.mes.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jinxu.mes.assembler.MoldUsageAssembler;
import com.jinxu.mes.common.exception.BizException;
import com.jinxu.mes.common.exception.NotFoundException;
import com.jinxu.mes.common.exception.ErrorMsg;
import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.dto.MoldUsageSaveDTO;
import com.jinxu.mes.entity.MoldDO;
import com.jinxu.mes.entity.MoldUsageDO;
import com.jinxu.mes.entity.ProductionOrderDO;
import com.jinxu.mes.entity.UserDO;
import com.jinxu.mes.enums.FlowActionEnum;
import com.jinxu.mes.enums.FlowBizTypeEnum;
import com.jinxu.mes.mapper.MoldMapper;
import com.jinxu.mes.mapper.MoldUsageMapper;
import com.jinxu.mes.mapper.ProductionOrderMapper;
import com.jinxu.mes.mapper.UserMapper;
import com.jinxu.mes.tenant.TenantContext;
import com.jinxu.mes.vo.MoldUsageVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 模具领用/归还服务
 */
@Service
@RequiredArgsConstructor
public class MoldUsageService {

    /** 资源名称（错误文案用） */
    private static final String RESOURCE_NAME = "模具领用记录";

    private final MoldUsageMapper moldUsageMapper;
    private final MoldMapper moldMapper;
    private final ProductionOrderMapper productionOrderMapper;
    private final UserMapper userMapper;
    private final MoldUsageAssembler moldUsageAssembler;
    private final FlowLogService flowLogService;

    /**
     * 分页查询（可按模具过滤，租户隔离，id 倒序）
     */
    public PageResult<MoldUsageVO> page(long page, long pageSize, Long moldId) {
        QueryWrapper<MoldUsageDO> qw = new QueryWrapper<>();
        qw.eq("tenant_id", TenantContext.getTenantId());
        if (moldId != null) {
            qw.eq("mold_id", moldId);
        }
        qw.orderByDesc("id");
        Page<MoldUsageDO> p = moldUsageMapper.selectPage(Page.of(page, pageSize), qw);
        List<MoldUsageVO> list = moldUsageAssembler.toVOList(p.getRecords());
        fillNames(list);
        return PageResult.of(list, p.getTotal(), page, pageSize);
    }

    /**
     * 详情（跨租户不可见）
     */
    public MoldUsageVO getById(Long id) {
        MoldUsageVO vo = moldUsageAssembler.toVO(loadById(id));
        fillNames(List.of(vo));
        return vo;
    }

    /**
     * 新增或更新（模具必须存在；check_out_at 必填，check_in_at 为空表示未归还）
     */
    @Transactional
    public MoldUsageVO save(MoldUsageSaveDTO dto) {
        Long tenantId = TenantContext.getTenantId();
        MoldDO mold = moldMapper.selectById(dto.getMoldId());
        if (mold == null || !tenantId.equals(mold.getTenantId())) {
            throw new NotFoundException(ErrorMsg.basicNotFound("模具"));
        }
        MoldUsageDO entity = moldUsageAssembler.toDO(dto);
        if (entity.getId() == null) {
            entity.setTenantId(tenantId);
            moldUsageMapper.insert(entity);
        } else {
            loadById(entity.getId());
            moldUsageMapper.updateById(entity);
        }
        MoldUsageVO vo = moldUsageAssembler.toVO(moldUsageMapper.selectById(entity.getId()));
        fillNames(List.of(vo));
        // 单据操作日志：领用记录无状态，用关键动作记录；check_in_at 非空视为归还
        boolean returned = entity.getCheckInAt() != null;
        flowLogService.recordAction(FlowBizTypeEnum.MOLD_USAGE, entity.getId(), null,
                entity.getId() == null ? FlowActionEnum.USE : (returned ? FlowActionEnum.RETURN : FlowActionEnum.UPDATE),
                entity.getId() == null ? "模具领用" : (returned ? "模具归还" : "修改模具领用记录"));
        return vo;
    }

    /**
     * 删除（逻辑删除）
     */
    @Transactional
    public void delete(Long id) {
        loadById(id);
        moldUsageMapper.deleteById(id);
        // 单据操作日志：删除落库成功后记录；领用记录无单号，bizNo 传 null，与业务同事务
        flowLogService.recordAction(FlowBizTypeEnum.MOLD_USAGE, id, null,
                FlowActionEnum.DELETE, "删除模具领用记录");
    }

    // ========= 私有 =========

    /** 加载并校验领用记录归属租户 */
    private MoldUsageDO loadById(Long id) {
        MoldUsageDO d = moldUsageMapper.selectById(id);
        if (d == null || !TenantContext.getTenantId().equals(d.getTenantId())) {
            throw new NotFoundException(ErrorMsg.basicNotFound(RESOURCE_NAME));
        }
        return d;
    }

    /** 批量回填模具名 / 工单号 / 领用人名（展示） */
    private void fillNames(List<MoldUsageVO> list) {
        if (list == null || list.isEmpty()) {
            return;
        }
        Long tenantId = TenantContext.getTenantId();
        List<Long> moldIds = collect(list, MoldUsageVO::getMoldId);
        List<Long> orderIds = collect(list, MoldUsageVO::getOrderId);
        List<Long> userIds = collect(list, MoldUsageVO::getUserId);

        Map<Long, String> moldNames = new LinkedHashMap<>();
        if (!moldIds.isEmpty()) {
            moldMapper.selectList(new QueryWrapper<MoldDO>()
                            .eq("tenant_id", tenantId).in("id", moldIds))
                    .forEach(m -> moldNames.put(m.getId(), m.getMoldName()));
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
        for (MoldUsageVO v : list) {
            if (v == null) {
                continue;
            }
            v.setMoldName(moldNames.get(v.getMoldId()));
            v.setOrderNo(orderNos.get(v.getOrderId()));
            v.setUserName(userNames.get(v.getUserId()));
        }
    }

    /** 抽取非空 id 集合 */
    private List<Long> collect(List<MoldUsageVO> list, java.util.function.Function<MoldUsageVO, Long> getter) {
        List<Long> ids = new ArrayList<>();
        for (MoldUsageVO v : list) {
            if (v != null) {
                Long id = getter.apply(v);
                if (id != null && !ids.contains(id)) {
                    ids.add(id);
                }
            }
        }
        return ids;
    }
}
