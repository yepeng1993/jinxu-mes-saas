package com.jinxu.mes.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jinxu.mes.assembler.BasicAssembler;
import com.jinxu.mes.common.exception.BizException;
import com.jinxu.mes.common.exception.NotFoundException;
import com.jinxu.mes.common.exception.ErrorMsg;
import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.dto.ProductSaveDTO;
import com.jinxu.mes.entity.ProductionOrderDO;
import com.jinxu.mes.entity.ProductDO;
import com.jinxu.mes.mapper.ProcessMapper;
import com.jinxu.mes.mapper.ProductMapper;
import com.jinxu.mes.mapper.ProductionOrderMapper;
import com.jinxu.mes.tenant.TenantContext;
import com.jinxu.mes.vo.ProductVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 产品档案服务
 */
@Service
@RequiredArgsConstructor
public class ProductService {

    /** 资源名称（错误文案用） */
    private static final String RESOURCE_NAME = "产品";

    private final ProductMapper productMapper;
    private final ProductionOrderMapper productionOrderMapper;
    private final BasicAssembler basicAssembler;

    /**
     * 分页查询（按编码/名称模糊匹配，租户隔离，id 倒序）
     */
    public PageResult<ProductVO> page(long page, long pageSize, String keyword) {
        QueryWrapper<ProductDO> qw = new QueryWrapper<>();
        qw.eq("tenant_id", TenantContext.getTenantId());
        if (keyword != null && !keyword.isBlank()) {
            qw.and(w -> w.like("product_code", keyword).or().like("product_name", keyword));
        }
        qw.orderByDesc("id");
        Page<ProductDO> p = productMapper.selectPage(Page.of(page, pageSize), qw);
        return PageResult.of(basicAssembler.toProductVOList(p.getRecords()), p.getTotal(), page, pageSize);
    }

    /**
     * 详情（跨租户不可见）
     */
    public ProductVO getById(Long id) {
        ProductDO d = productMapper.selectById(id);
        if (d == null || !TenantContext.getTenantId().equals(d.getTenantId())) {
            throw new NotFoundException(ErrorMsg.basicNotFound(RESOURCE_NAME));
        }
        return basicAssembler.toProductVO(d);
    }

    /**
     * 新增或更新（编码同租户内唯一）
     */
    @Transactional
    public ProductVO save(ProductSaveDTO dto) {
        ProductDO entity = basicAssembler.toProductDO(dto);
        Long tenantId = TenantContext.getTenantId();
        if (entity.getId() == null) {
            Long exist = productMapper.selectCount(new QueryWrapper<ProductDO>()
                    .eq("tenant_id", tenantId)
                    .eq("product_code", entity.getProductCode()));
            if (exist > 0) {
                throw new BizException(400, ErrorMsg.basicCodeExists(RESOURCE_NAME, entity.getProductCode()));
            }
            entity.setTenantId(tenantId);
            productMapper.insert(entity);
        } else {
            ProductDO current = productMapper.selectById(entity.getId());
            if (current == null || !tenantId.equals(current.getTenantId())) {
                throw new NotFoundException(ErrorMsg.basicNotFound(RESOURCE_NAME));
            }
            productMapper.updateById(entity);
        }
        return basicAssembler.toProductVO(entity);
    }

    /**
     * 删除（逻辑删除，被生产工单引用的产品不可删除）
     */
    @Transactional
    public void delete(Long id) {
        ProductDO current = productMapper.selectById(id);
        if (current == null || !TenantContext.getTenantId().equals(current.getTenantId())) {
            throw new NotFoundException(ErrorMsg.basicNotFound(RESOURCE_NAME));
        }
        Long refs = productionOrderMapper.selectCount(new QueryWrapper<ProductionOrderDO>()
                .eq("product_id", id)
                .eq("tenant_id", TenantContext.getTenantId()));
        if (refs > 0) {
            throw new BizException(ErrorMsg.basicInUse(RESOURCE_NAME));
        }
        productMapper.deleteById(id);
    }
}
