package com.jinxu.mes.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jinxu.mes.assembler.BasicAssembler;
import com.jinxu.mes.common.exception.BizException;
import com.jinxu.mes.common.exception.NotFoundException;
import com.jinxu.mes.common.exception.ErrorMsg;
import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.dto.WarehouseSaveDTO;
import com.jinxu.mes.entity.StockDO;
import com.jinxu.mes.entity.WarehouseDO;
import com.jinxu.mes.mapper.StockMapper;
import com.jinxu.mes.mapper.WarehouseMapper;
import com.jinxu.mes.tenant.TenantContext;
import com.jinxu.mes.vo.WarehouseVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 仓库档案服务
 */
@Service
@RequiredArgsConstructor
public class WarehouseService {

    /** 资源名称（错误文案用） */
    private static final String RESOURCE_NAME = "仓库";

    private final WarehouseMapper warehouseMapper;
    private final StockMapper stockMapper;
    private final BasicAssembler basicAssembler;

    /**
     * 分页查询（按编码/名称模糊匹配，租户隔离，id 倒序）
     */
    public PageResult<WarehouseVO> page(long page, long pageSize, String keyword) {
        QueryWrapper<WarehouseDO> qw = new QueryWrapper<>();
        qw.eq("tenant_id", TenantContext.getTenantId());
        if (keyword != null && !keyword.isBlank()) {
            qw.and(w -> w.like("warehouse_code", keyword).or().like("warehouse_name", keyword));
        }
        qw.orderByDesc("id");
        Page<WarehouseDO> p = warehouseMapper.selectPage(Page.of(page, pageSize), qw);
        return PageResult.of(basicAssembler.toWarehouseVOList(p.getRecords()), p.getTotal(), page, pageSize);
    }

    /**
     * 详情（跨租户不可见）
     */
    public WarehouseVO getById(Long id) {
        WarehouseDO d = warehouseMapper.selectById(id);
        if (d == null || !TenantContext.getTenantId().equals(d.getTenantId())) {
            throw new NotFoundException(ErrorMsg.basicNotFound(RESOURCE_NAME));
        }
        return basicAssembler.toWarehouseVO(d);
    }

    /**
     * 新增或更新（编码同租户内唯一）
     */
    @Transactional
    public WarehouseVO save(WarehouseSaveDTO dto) {
        WarehouseDO entity = basicAssembler.toWarehouseDO(dto);
        Long tenantId = TenantContext.getTenantId();
        if (entity.getId() == null) {
            Long exist = warehouseMapper.selectCount(new QueryWrapper<WarehouseDO>()
                    .eq("tenant_id", tenantId)
                    .eq("warehouse_code", entity.getWarehouseCode()));
            if (exist > 0) {
                throw new BizException(400, ErrorMsg.basicCodeExists(RESOURCE_NAME, entity.getWarehouseCode()));
            }
            entity.setTenantId(tenantId);
            warehouseMapper.insert(entity);
        } else {
            WarehouseDO current = warehouseMapper.selectById(entity.getId());
            if (current == null || !tenantId.equals(current.getTenantId())) {
                throw new NotFoundException(ErrorMsg.basicNotFound(RESOURCE_NAME));
            }
            warehouseMapper.updateById(entity);
        }
        return basicAssembler.toWarehouseVO(entity);
    }

    /**
     * 删除（逻辑删除，被库存引用的仓库不可删除）
     */
    @Transactional
    public void delete(Long id) {
        WarehouseDO current = warehouseMapper.selectById(id);
        if (current == null || !TenantContext.getTenantId().equals(current.getTenantId())) {
            throw new NotFoundException(ErrorMsg.basicNotFound(RESOURCE_NAME));
        }
        Long refs = stockMapper.selectCount(new QueryWrapper<StockDO>()
                .eq("warehouse_id", id)
                .eq("tenant_id", TenantContext.getTenantId()));
        if (refs > 0) {
            throw new BizException(ErrorMsg.basicInUse(RESOURCE_NAME));
        }
        warehouseMapper.deleteById(id);
    }
}
