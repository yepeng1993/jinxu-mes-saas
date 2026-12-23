package com.jinxu.mes.service;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jinxu.mes.assembler.WasteAssembler;
import com.jinxu.mes.common.exception.BizException;
import com.jinxu.mes.common.exception.NotFoundException;
import com.jinxu.mes.common.exception.ErrorMsg;
import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.dto.WasteSaveDTO;
import com.jinxu.mes.entity.WasteDO;
import com.jinxu.mes.enums.FlowActionEnum;
import com.jinxu.mes.enums.FlowBizTypeEnum;
import com.jinxu.mes.mapper.WasteMapper;
import com.jinxu.mes.tenant.TenantContext;
import com.jinxu.mes.vo.WasteVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

/**
 * 废料登记服务
 */
@Service
@RequiredArgsConstructor
public class WasteService {

    /** 资源名称（错误文案用） */
    private static final String RESOURCE_NAME = "废料";

    private final WasteMapper wasteMapper;
    private final WasteAssembler wasteAssembler;
    private final FlowLogService flowLogService;

    /**
     * 分页查询（按废料单号模糊匹配，租户隔离，id 倒序）
     */
    public PageResult<WasteVO> page(long page, long pageSize, String keyword) {
        QueryWrapper<WasteDO> qw = new QueryWrapper<>();
        qw.eq("tenant_id", TenantContext.getTenantId());
        if (keyword != null && !keyword.isBlank()) {
            qw.like("waste_no", keyword);
        }
        qw.orderByDesc("id");
        Page<WasteDO> p = wasteMapper.selectPage(Page.of(page, pageSize), qw);
        return PageResult.of(wasteAssembler.toVOList(p.getRecords()), p.getTotal(), page, pageSize);
    }

    /**
     * 详情（跨租户不可见）
     */
    public WasteVO getById(Long id) {
        WasteDO d = wasteMapper.selectById(id);
        if (d == null || !TenantContext.getTenantId().equals(d.getTenantId())) {
            throw new NotFoundException(ErrorMsg.basicNotFound(RESOURCE_NAME));
        }
        return wasteAssembler.toVO(d);
    }

    /**
     * 新增或更新（废料单号同租户唯一，数量必须大于 0）
     */
    @Transactional
    public WasteVO save(WasteSaveDTO dto) {
        BigDecimal qty = dto.getQuantity();
        if (qty == null || qty.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BizException(ErrorMsg.QTY_MUST_POSITIVE);
        }
        WasteDO entity = wasteAssembler.toDO(dto);
        Long tenantId = TenantContext.getTenantId();
        // 是否新增：id 为空视为新建，用于区分操作日志动作
        boolean isNew = entity.getId() == null;
        if (isNew) {
            Long exist = wasteMapper.selectCount(new QueryWrapper<WasteDO>()
                    .eq("tenant_id", tenantId)
                    .eq("waste_no", entity.getWasteNo()));
            if (exist > 0) {
                throw new BizException(400, ErrorMsg.basicCodeExists(RESOURCE_NAME, entity.getWasteNo()));
            }
            entity.setTenantId(tenantId);
            entity.setCreatedBy(currentUserId());
            wasteMapper.insert(entity);
        } else {
            WasteDO current = wasteMapper.selectById(entity.getId());
            if (current == null || !tenantId.equals(current.getTenantId())) {
                throw new NotFoundException(ErrorMsg.basicNotFound(RESOURCE_NAME));
            }
            Long exist = wasteMapper.selectCount(new QueryWrapper<WasteDO>()
                    .eq("tenant_id", tenantId)
                    .eq("waste_no", entity.getWasteNo())
                    .ne("id", entity.getId()));
            if (exist > 0) {
                throw new BizException(400, ErrorMsg.basicCodeExists(RESOURCE_NAME, entity.getWasteNo()));
            }
            wasteMapper.updateById(entity);
        }
        // 单据操作日志：废料单无状态，用关键动作记录，落库成功后与业务同事务
        flowLogService.recordAction(FlowBizTypeEnum.WASTE, entity.getId(), entity.getWasteNo(),
                isNew ? FlowActionEnum.CREATE : FlowActionEnum.UPDATE,
                isNew ? "登记废料单" : "修改废料单");
        return wasteAssembler.toVO(entity);
    }

    /**
     * 删除（逻辑删除）
     */
    @Transactional
    public void delete(Long id) {
        WasteDO current = wasteMapper.selectById(id);
        if (current == null || !TenantContext.getTenantId().equals(current.getTenantId())) {
            throw new NotFoundException(ErrorMsg.basicNotFound(RESOURCE_NAME));
        }
        wasteMapper.deleteById(id);
        // 单据操作日志：删除落库成功后记录，与业务同事务
        flowLogService.recordAction(FlowBizTypeEnum.WASTE, id, current.getWasteNo(),
                FlowActionEnum.DELETE, "删除废料单");
    }

    private Long currentUserId() {
        try {
            return StpUtil.getLoginIdAsLong();
        } catch (Exception e) {
            return null;
        }
    }
}
