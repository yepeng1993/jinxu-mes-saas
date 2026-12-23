package com.jinxu.mes.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jinxu.mes.assembler.BomAssembler;
import com.jinxu.mes.common.exception.BizException;
import com.jinxu.mes.common.exception.NotFoundException;
import com.jinxu.mes.common.exception.ErrorMsg;
import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.dto.BomSaveDTO;
import com.jinxu.mes.entity.BomDO;
import com.jinxu.mes.entity.MaterialDO;
import com.jinxu.mes.mapper.BomMapper;
import com.jinxu.mes.mapper.MaterialMapper;
import com.jinxu.mes.tenant.TenantContext;
import com.jinxu.mes.vo.BomVO;
import com.jinxu.mes.vo.ProductBomVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * BOM（物料清单）服务
 */
@Service
@RequiredArgsConstructor
public class BomService {

    /** 资源名称（错误文案用） */
    private static final String RESOURCE_NAME = "BOM";

    private final BomMapper bomMapper;
    private final MaterialMapper materialMapper;
    private final BomAssembler bomAssembler;

    /**
     * 分页查询（按备注模糊匹配，租户隔离，id 倒序）
     */
    public PageResult<BomVO> page(long page, long pageSize, String keyword) {
        QueryWrapper<BomDO> qw = new QueryWrapper<>();
        qw.eq("tenant_id", TenantContext.getTenantId());
        if (keyword != null && !keyword.isBlank()) {
            qw.like("remark", keyword);
        }
        qw.orderByDesc("id");
        Page<BomDO> p = bomMapper.selectPage(Page.of(page, pageSize), qw);
        return PageResult.of(bomAssembler.toVOList(p.getRecords()), p.getTotal(), page, pageSize);
    }

    /**
     * 详情（跨租户不可见）
     */
    public BomVO getById(Long id) {
        BomDO d = bomMapper.selectById(id);
        if (d == null || !TenantContext.getTenantId().equals(d.getTenantId())) {
            throw new NotFoundException(ErrorMsg.basicNotFound(RESOURCE_NAME));
        }
        return bomAssembler.toVO(d);
    }

    /**
     * 新增或更新（用量必须大于 0）
     */
    @Transactional
    public BomVO save(BomSaveDTO dto) {
        BigDecimal qty = dto.getQuantity();
        if (qty == null || qty.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BizException(ErrorMsg.QTY_MUST_POSITIVE);
        }
        BomDO entity = bomAssembler.toDO(dto);
        Long tenantId = TenantContext.getTenantId();
        if (entity.getId() == null) {
            entity.setTenantId(tenantId);
            bomMapper.insert(entity);
        } else {
            BomDO current = bomMapper.selectById(entity.getId());
            if (current == null || !tenantId.equals(current.getTenantId())) {
                throw new NotFoundException(ErrorMsg.basicNotFound(RESOURCE_NAME));
            }
            bomMapper.updateById(entity);
        }
        return bomAssembler.toVO(entity);
    }

    /**
     * 删除
     */
    @Transactional
    public void delete(Long id) {
        BomDO current = bomMapper.selectById(id);
        if (current == null || !TenantContext.getTenantId().equals(current.getTenantId())) {
            throw new NotFoundException(ErrorMsg.basicNotFound(RESOURCE_NAME));
        }
        bomMapper.deleteById(id);
    }

    /**
     * 按产品查询 BOM 用料明细（租户隔离，按 id 升序）。
     * <p>供前端与工单生成复用。</p>
     *
     * @param productId 产品ID
     * @return BOM 行列表（无则空列表）
     */
    public List<BomDO> listByProduct(Long productId) {
        if (productId == null) {
            return new ArrayList<>();
        }
        return bomMapper.selectList(new QueryWrapper<BomDO>()
                .eq("tenant_id", TenantContext.getTenantId())
                .eq("product_id", productId)
                .orderByAsc("id"));
    }

    /**
     * 按产品查询 BOM 用料（含物料名称/规格/单位），供前端展示/带出用料。
     *
     * @param productId 产品ID
     * @return 用料 VO 列表（无则空列表）
     */
    public List<ProductBomVO> listBomDetailsByProduct(Long productId) {
        List<BomDO> boms = listByProduct(productId);
        if (boms.isEmpty()) {
            return new ArrayList<>();
        }
        // 批量取物料信息，避免逐行查询
        Set<Long> materialIds = new LinkedHashSet<>();
        for (BomDO bom : boms) {
            if (bom.getMaterialId() != null) {
                materialIds.add(bom.getMaterialId());
            }
        }
        Map<Long, MaterialDO> materialMap = new HashMap<>();
        if (!materialIds.isEmpty()) {
            List<MaterialDO> materials = materialMapper.selectList(new QueryWrapper<MaterialDO>()
                    .eq("tenant_id", TenantContext.getTenantId())
                    .in("id", materialIds));
            for (MaterialDO m : materials) {
                materialMap.put(m.getId(), m);
            }
        }
        List<ProductBomVO> result = new ArrayList<>();
        for (BomDO bom : boms) {
            ProductBomVO vo = new ProductBomVO();
            vo.setId(bom.getId());
            vo.setProductId(bom.getProductId());
            vo.setMaterialId(bom.getMaterialId());
            vo.setQuantity(bom.getQuantity());
            vo.setScrapRate(bom.getScrapRate());
            vo.setRemark(bom.getRemark());
            MaterialDO m = materialMap.get(bom.getMaterialId());
            if (m != null) {
                vo.setMaterialCode(m.getMaterialCode());
                vo.setMaterialName(m.getMaterialName());
                vo.setSpec(m.getSpec());
                vo.setUnit(m.getUnit());
            }
            result.add(vo);
        }
        return result;
    }
}
