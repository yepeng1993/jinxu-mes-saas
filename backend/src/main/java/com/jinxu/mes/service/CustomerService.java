package com.jinxu.mes.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jinxu.mes.assembler.BasicAssembler;
import com.jinxu.mes.common.exception.BizException;
import com.jinxu.mes.common.exception.NotFoundException;
import com.jinxu.mes.common.exception.ErrorMsg;
import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.dto.CustomerSaveDTO;
import com.jinxu.mes.entity.CustomerDO;
import com.jinxu.mes.entity.SalesOrderDO;
import com.jinxu.mes.mapper.CustomerMapper;
import com.jinxu.mes.mapper.SalesOrderMapper;
import com.jinxu.mes.tenant.TenantContext;
import com.jinxu.mes.vo.CustomerVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 客户档案服务
 */
@Service
@RequiredArgsConstructor
public class CustomerService {

    /** 资源名称（错误文案用） */
    private static final String RESOURCE_NAME = "客户";

    private final CustomerMapper customerMapper;
    private final SalesOrderMapper salesOrderMapper;
    private final BasicAssembler basicAssembler;

    /**
     * 分页查询（按编码/名称模糊匹配，租户隔离，id 倒序）
     */
    public PageResult<CustomerVO> page(long page, long pageSize, String keyword) {
        QueryWrapper<CustomerDO> qw = new QueryWrapper<>();
        qw.eq("tenant_id", TenantContext.getTenantId());
        if (keyword != null && !keyword.isBlank()) {
            qw.and(w -> w.like("customer_code", keyword).or().like("customer_name", keyword));
        }
        qw.orderByDesc("id");
        Page<CustomerDO> p = customerMapper.selectPage(Page.of(page, pageSize), qw);
        return PageResult.of(basicAssembler.toCustomerVOList(p.getRecords()), p.getTotal(), page, pageSize);
    }

    /**
     * 详情（跨租户不可见）
     */
    public CustomerVO getById(Long id) {
        CustomerDO d = customerMapper.selectById(id);
        if (d == null || !TenantContext.getTenantId().equals(d.getTenantId())) {
            throw new NotFoundException(ErrorMsg.basicNotFound(RESOURCE_NAME));
        }
        return basicAssembler.toCustomerVO(d);
    }

    /**
     * 新增或更新（编码同租户内唯一）
     */
    @Transactional
    public CustomerVO save(CustomerSaveDTO dto) {
        CustomerDO entity = basicAssembler.toCustomerDO(dto);
        Long tenantId = TenantContext.getTenantId();
        if (entity.getId() == null) {
            Long exist = customerMapper.selectCount(new QueryWrapper<CustomerDO>()
                    .eq("tenant_id", tenantId)
                    .eq("customer_code", entity.getCustomerCode()));
            if (exist > 0) {
                throw new BizException(400, ErrorMsg.basicCodeExists(RESOURCE_NAME, entity.getCustomerCode()));
            }
            entity.setTenantId(tenantId);
            customerMapper.insert(entity);
        } else {
            CustomerDO current = customerMapper.selectById(entity.getId());
            if (current == null || !tenantId.equals(current.getTenantId())) {
                throw new NotFoundException(ErrorMsg.basicNotFound(RESOURCE_NAME));
            }
            customerMapper.updateById(entity);
        }
        return basicAssembler.toCustomerVO(entity);
    }

    /**
     * 删除（逻辑删除，被销售订单引用的客户不可删除）
     */
    @Transactional
    public void delete(Long id) {
        CustomerDO current = customerMapper.selectById(id);
        if (current == null || !TenantContext.getTenantId().equals(current.getTenantId())) {
            throw new NotFoundException(ErrorMsg.basicNotFound(RESOURCE_NAME));
        }
        Long refs = salesOrderMapper.selectCount(new QueryWrapper<SalesOrderDO>()
                .eq("customer_id", id)
                .eq("tenant_id", TenantContext.getTenantId()));
        if (refs > 0) {
            throw new BizException(ErrorMsg.basicInUse(RESOURCE_NAME));
        }
        customerMapper.deleteById(id);
    }
}
