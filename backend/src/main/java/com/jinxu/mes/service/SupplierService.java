package com.jinxu.mes.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jinxu.mes.assembler.BasicAssembler;
import com.jinxu.mes.common.exception.BizException;
import com.jinxu.mes.common.exception.NotFoundException;
import com.jinxu.mes.common.exception.ErrorMsg;
import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.dto.SupplierSaveDTO;
import com.jinxu.mes.entity.OutsourcingIssueDO;
import com.jinxu.mes.entity.SupplierDO;
import com.jinxu.mes.mapper.OutsourcingIssueMapper;
import com.jinxu.mes.mapper.SupplierMapper;
import com.jinxu.mes.tenant.TenantContext;
import com.jinxu.mes.vo.SupplierVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 供应商档案服务
 */
@Service
@RequiredArgsConstructor
public class SupplierService {

    /** 资源名称（错误文案用） */
    private static final String RESOURCE_NAME = "供应商";

    private final SupplierMapper supplierMapper;
    private final OutsourcingIssueMapper outsourcingIssueMapper;
    private final BasicAssembler basicAssembler;

    /**
     * 分页查询（按编码/名称模糊匹配，租户隔离，id 倒序）
     */
    public PageResult<SupplierVO> page(long page, long pageSize, String keyword) {
        QueryWrapper<SupplierDO> qw = new QueryWrapper<>();
        qw.eq("tenant_id", TenantContext.getTenantId());
        if (keyword != null && !keyword.isBlank()) {
            qw.and(w -> w.like("supplier_code", keyword).or().like("supplier_name", keyword));
        }
        qw.orderByDesc("id");
        Page<SupplierDO> p = supplierMapper.selectPage(Page.of(page, pageSize), qw);
        return PageResult.of(basicAssembler.toSupplierVOList(p.getRecords()), p.getTotal(), page, pageSize);
    }

    /**
     * 详情（跨租户不可见）
     */
    public SupplierVO getById(Long id) {
        SupplierDO d = supplierMapper.selectById(id);
        if (d == null || !TenantContext.getTenantId().equals(d.getTenantId())) {
            throw new NotFoundException(ErrorMsg.basicNotFound(RESOURCE_NAME));
        }
        return basicAssembler.toSupplierVO(d);
    }

    /**
     * 新增或更新（编码同租户内唯一）
     */
    @Transactional
    public SupplierVO save(SupplierSaveDTO dto) {
        SupplierDO entity = basicAssembler.toSupplierDO(dto);
        Long tenantId = TenantContext.getTenantId();
        if (entity.getId() == null) {
            Long exist = supplierMapper.selectCount(new QueryWrapper<SupplierDO>()
                    .eq("tenant_id", tenantId)
                    .eq("supplier_code", entity.getSupplierCode()));
            if (exist > 0) {
                throw new BizException(400, ErrorMsg.basicCodeExists(RESOURCE_NAME, entity.getSupplierCode()));
            }
            entity.setTenantId(tenantId);
            supplierMapper.insert(entity);
        } else {
            SupplierDO current = supplierMapper.selectById(entity.getId());
            if (current == null || !tenantId.equals(current.getTenantId())) {
                throw new NotFoundException(ErrorMsg.basicNotFound(RESOURCE_NAME));
            }
            supplierMapper.updateById(entity);
        }
        return basicAssembler.toSupplierVO(entity);
    }

    /**
     * 删除（逻辑删除，被外协发料单引用的供应商不可删除）
     */
    @Transactional
    public void delete(Long id) {
        SupplierDO current = supplierMapper.selectById(id);
        if (current == null || !TenantContext.getTenantId().equals(current.getTenantId())) {
            throw new NotFoundException(ErrorMsg.basicNotFound(RESOURCE_NAME));
        }
        Long refs = outsourcingIssueMapper.selectCount(new QueryWrapper<OutsourcingIssueDO>()
                .eq("supplier_id", id)
                .eq("tenant_id", TenantContext.getTenantId()));
        if (refs > 0) {
            throw new BizException(ErrorMsg.basicInUse(RESOURCE_NAME));
        }
        supplierMapper.deleteById(id);
    }
}
