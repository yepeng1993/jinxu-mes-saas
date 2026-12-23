package com.jinxu.mes.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jinxu.mes.assembler.MoldAssembler;
import com.jinxu.mes.common.exception.BizException;
import com.jinxu.mes.common.exception.NotFoundException;
import com.jinxu.mes.common.exception.ErrorMsg;
import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.dto.MoldSaveDTO;
import com.jinxu.mes.entity.MoldDO;
import com.jinxu.mes.entity.MoldRepairDO;
import com.jinxu.mes.entity.MoldUsageDO;
import com.jinxu.mes.entity.ProductDO;
import com.jinxu.mes.enums.FlowActionEnum;
import com.jinxu.mes.enums.FlowBizTypeEnum;
import com.jinxu.mes.mapper.MoldMapper;
import com.jinxu.mes.mapper.MoldRepairMapper;
import com.jinxu.mes.mapper.MoldUsageMapper;
import com.jinxu.mes.mapper.ProductMapper;
import com.jinxu.mes.tenant.TenantContext;
import com.jinxu.mes.vo.MoldOptionVO;
import com.jinxu.mes.vo.MoldVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 模具档案服务
 */
@Service
@RequiredArgsConstructor
public class MoldService {

    /** 资源名称（错误文案用） */
    private static final String RESOURCE_NAME = "模具";

    private final MoldMapper moldMapper;
    private final MoldUsageMapper moldUsageMapper;
    private final MoldRepairMapper moldRepairMapper;
    private final ProductMapper productMapper;
    private final MoldAssembler moldAssembler;
    private final FlowLogService flowLogService;

    /**
     * 分页查询（按编号/名称模糊匹配，状态过滤，租户隔离，id 倒序）
     */
    public PageResult<MoldVO> page(long page, long pageSize, String keyword, Integer status) {
        QueryWrapper<MoldDO> qw = new QueryWrapper<>();
        qw.eq("tenant_id", TenantContext.getTenantId());
        if (keyword != null && !keyword.isBlank()) {
            qw.and(w -> w.like("mold_code", keyword).or().like("mold_name", keyword));
        }
        if (status != null) {
            qw.eq("status", status);
        }
        qw.orderByDesc("id");
        Page<MoldDO> p = moldMapper.selectPage(Page.of(page, pageSize), qw);
        List<MoldVO> list = moldAssembler.toVOList(p.getRecords());
        fillProductName(list);
        return PageResult.of(list, p.getTotal(), page, pageSize);
    }

    /**
     * 下拉选项（轻量：id/编号/名称，当前租户，编号升序）
     */
    public List<MoldOptionVO> options() {
        QueryWrapper<MoldDO> qw = new QueryWrapper<>();
        qw.select("id", "mold_code", "mold_name");
        qw.eq("tenant_id", TenantContext.getTenantId());
        qw.orderByAsc("mold_code");
        return moldMapper.selectList(qw).stream().map(moldAssembler::toOptionVO).toList();
    }

    /**
     * 详情（跨租户不可见）
     */
    public MoldVO getById(Long id) {
        MoldVO vo = moldAssembler.toVO(loadById(id));
        fillProductName(List.of(vo));
        return vo;
    }

    /**
     * 新增或更新（模具编号同租户内唯一）
     */
    @Transactional
    public MoldVO save(MoldSaveDTO dto) {
        MoldDO entity = moldAssembler.toDO(dto);
        Long tenantId = TenantContext.getTenantId();
        // 是否新增：id 为空视为新建，用于区分操作日志动作
        boolean isNew = entity.getId() == null;
        // 变更前状态：更新时取原模具状态，新增为 null
        Integer fromStatus = null;
        if (isNew) {
            Long exist = moldMapper.selectCount(new QueryWrapper<MoldDO>()
                    .eq("tenant_id", tenantId)
                    .eq("mold_code", entity.getMoldCode()));
            if (exist > 0) {
                throw new BizException(400, ErrorMsg.basicCodeExists(RESOURCE_NAME, entity.getMoldCode()));
            }
            entity.setTenantId(tenantId);
            moldMapper.insert(entity);
        } else {
            MoldDO exist = loadById(entity.getId());
            fromStatus = exist.getStatus();
            moldMapper.updateById(entity);
        }
        MoldVO vo = moldAssembler.toVO(moldMapper.selectById(entity.getId()));
        fillProductName(List.of(vo));
        // 单据操作日志：落库成功后记录，与业务同事务
        flowLogService.recordStatus(FlowBizTypeEnum.MOLD, entity.getId(), entity.getMoldCode(),
                isNew ? FlowActionEnum.CREATE : FlowActionEnum.UPDATE,
                fromStatus, entity.getStatus() == null ? fromStatus : entity.getStatus());
        return vo;
    }

    /**
     * 删除（逻辑删除，被领用/修模记录引用的模具不可删除）
     */
    @Transactional
    public void delete(Long id) {
        MoldDO exist = loadById(id);
        Long tenantId = TenantContext.getTenantId();
        Long usageRefs = moldUsageMapper.selectCount(new QueryWrapper<MoldUsageDO>()
                .eq("tenant_id", tenantId).eq("mold_id", id));
        Long repairRefs = moldRepairMapper.selectCount(new QueryWrapper<MoldRepairDO>()
                .eq("tenant_id", tenantId).eq("mold_id", id));
        if (usageRefs + repairRefs > 0) {
            throw new BizException(ErrorMsg.basicInUse(RESOURCE_NAME));
        }
        moldMapper.deleteById(id);
        // 单据操作日志：删除落库成功后记录，与业务同事务
        flowLogService.recordStatus(FlowBizTypeEnum.MOLD, id, exist.getMoldCode(),
                FlowActionEnum.DELETE, exist.getStatus(), null);
    }

    // ========= 私有 =========

    /** 加载并校验模具归属租户 */
    private MoldDO loadById(Long id) {
        MoldDO d = moldMapper.selectById(id);
        if (d == null || !TenantContext.getTenantId().equals(d.getTenantId())) {
            throw new NotFoundException(ErrorMsg.basicNotFound(RESOURCE_NAME));
        }
        return d;
    }

    /** 批量回填产品名（展示） */
    private void fillProductName(List<MoldVO> list) {
        if (list == null || list.isEmpty()) {
            return;
        }
        List<Long> ids = new ArrayList<>();
        for (MoldVO v : list) {
            if (v != null && v.getProductId() != null) {
                ids.add(v.getProductId());
            }
        }
        if (ids.isEmpty()) {
            return;
        }
        Map<Long, String> nameMap = productMapper.selectList(new QueryWrapper<ProductDO>()
                        .eq("tenant_id", TenantContext.getTenantId())
                        .in("id", ids)).stream()
                .collect(Collectors.toMap(ProductDO::getId, ProductDO::getProductName, (a, b) -> a));
        for (MoldVO v : list) {
            if (v != null && v.getProductId() != null) {
                v.setProductName(nameMap.get(v.getProductId()));
            }
        }
    }
}
