package com.jinxu.mes.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jinxu.mes.assembler.MaterialAssembler;
import com.jinxu.mes.common.exception.BizException;
import com.jinxu.mes.common.exception.NotFoundException;
import com.jinxu.mes.common.exception.ErrorMsg;
import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.dto.MaterialSaveDTO;
import com.jinxu.mes.entity.MaterialDO;
import com.jinxu.mes.mapper.MaterialMapper;
import com.jinxu.mes.tenant.TenantContext;
import com.jinxu.mes.vo.MaterialOptionVO;
import com.jinxu.mes.vo.MaterialVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * 物料档案服务
 * ★ 差异化：板材自动换算（单张重量 / 吨↔张）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MaterialService {

    private final MaterialMapper materialMapper;
    private final MaterialAssembler materialAssembler;

    /**
     * 分页查询
     */
    public PageResult<MaterialVO> page(long page, long pageSize, String keyword, Boolean isPlate) {
        QueryWrapper<MaterialDO> qw = new QueryWrapper<>();
        qw.eq("tenant_id", TenantContext.getTenantId());
        if (keyword != null && !keyword.isBlank()) {
            qw.and(w -> w.like("material_code", keyword).or().like("material_name", keyword));
        }
        if (isPlate != null) {
            qw.eq("is_plate", isPlate);
        }
        qw.orderByDesc("created_at");
        Page<MaterialDO> p = materialMapper.selectPage(Page.of(page, pageSize), qw);
        return PageResult.of(materialAssembler.toVOList(p.getRecords()), p.getTotal(), page, pageSize);
    }

    /**
     * 下拉选项查询（轻量，仅返回 id/编码/名称/吨张系数）
     * <p>
     * 供前端下拉选择器使用，避免按分页接口拉全量造成的静默截断（评审项 C-4）。
     *
     * @param isPlate 是否仅返回板材，null 表示全部
     * @return 选项列表（按物料编码升序）
     */
    public List<MaterialOptionVO> options(Boolean isPlate) {
        QueryWrapper<MaterialDO> qw = new QueryWrapper<>();
        qw.select("id", "material_code", "material_name", "ton_to_sheet");
        qw.eq("tenant_id", TenantContext.getTenantId());
        if (isPlate != null) {
            qw.eq("is_plate", isPlate);
        }
        qw.orderByAsc("material_code");
        return materialMapper.selectList(qw).stream().map(m -> {
            MaterialOptionVO vo = new MaterialOptionVO();
            vo.setId(m.getId());
            vo.setMaterialCode(m.getMaterialCode());
            vo.setMaterialName(m.getMaterialName());
            vo.setTonToSheet(m.getTonToSheet());
            return vo;
        }).toList();
    }

    /**
     * 新增/更新物料
     * 如果是板材，自动计算单张重量和吨→张系数
     */
    @Transactional
    public MaterialVO save(MaterialSaveDTO dto) {
        MaterialDO material = materialAssembler.toDO(dto);
        // 唯一性校验
        if (material.getId() == null) {
            Long exist = materialMapper.selectCount(
                    new QueryWrapper<MaterialDO>()
                            .eq("tenant_id", TenantContext.getTenantId())
                            .eq("material_code", material.getMaterialCode())
            );
            if (exist > 0) {
                throw new BizException(ErrorMsg.materialCodeExists(material.getMaterialCode()));
            }
        }
        // ★ 板材自动计算
        if (Boolean.TRUE.equals(material.getIsPlate())) {
            if (material.getDensity() == null) {
                material.setDensity(BigDecimal.valueOf(7.85)); // 钢默认
            }
            material.calcSheetWeight();
        }
        // 插入/更新
        if (material.getId() == null) {
            materialMapper.insert(material);
        } else {
            materialMapper.updateById(material);
        }
        return materialAssembler.toVO(material);
    }

    /**
     * 板材吨 → 张换算
     * 常用于采购入库录入吨，需要换算出张数
     */
    public BigDecimal tonToSheet(Long materialId, BigDecimal tons) {
        MaterialDO m = materialMapper.selectById(materialId);
        if (m == null) throw new NotFoundException(ErrorMsg.materialNotFound());
        if (!Boolean.TRUE.equals(m.getIsPlate())) throw new BizException(ErrorMsg.MATERIAL_NOT_PLATE);
        return m.tonToSheet(tons);
    }

    /**
     * 板材张 → 吨换算
     */
    public BigDecimal sheetToTon(Long materialId, BigDecimal sheets) {
        MaterialDO m = materialMapper.selectById(materialId);
        if (m == null) throw new NotFoundException(ErrorMsg.materialNotFound());
        return m.sheetToTon(sheets);
    }

    /**
     * 详情
     */
    public MaterialVO getById(Long id) {
        MaterialDO m = materialMapper.selectById(id);
        if (m == null || !m.getTenantId().equals(TenantContext.getTenantId())) {
            throw new NotFoundException(ErrorMsg.materialNotFound());
        }
        return materialAssembler.toVO(m);
    }

    /**
     * 禁用（逻辑删除）
     */
    @Transactional
    public void delete(Long id) {
        materialMapper.deleteById(id);
    }
}
