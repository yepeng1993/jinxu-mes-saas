package com.jinxu.mes.assembler;

import com.jinxu.mes.dto.MaterialSaveDTO;
import com.jinxu.mes.entity.MaterialDO;
import com.jinxu.mes.vo.MaterialVO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 物料 DO / DTO / VO 转换器
 */
@Component
public class MaterialAssembler {

    /** DO → VO */
    public MaterialVO toVO(MaterialDO d) {
        if (d == null) {
            return null;
        }
        MaterialVO v = new MaterialVO();
        v.setId(d.getId());
        v.setTenantId(d.getTenantId());
        v.setCreatedAt(d.getCreatedAt());
        v.setUpdatedAt(d.getUpdatedAt());
        v.setIsDeleted(d.getIsDeleted());
        v.setMaterialCode(d.getMaterialCode());
        v.setMaterialName(d.getMaterialName());
        v.setCategoryId(d.getCategoryId());
        v.setSpec(d.getSpec());
        v.setUnit(d.getUnit());
        v.setPurchaseUnit(d.getPurchaseUnit());
        v.setSafetyStock(d.getSafetyStock());
        v.setIsPlate(d.getIsPlate());
        v.setMaterialGrade(d.getMaterialGrade());
        v.setThicknessMm(d.getThicknessMm());
        v.setWidthMm(d.getWidthMm());
        v.setLengthMm(d.getLengthMm());
        v.setDensity(d.getDensity());
        v.setSheetWeight(d.getSheetWeight());
        v.setTonToSheet(d.getTonToSheet());
        v.setUnitPrice(d.getUnitPrice());
        v.setImageUrl(d.getImageUrl());
        v.setRemark(d.getRemark());
        // categoryName 来自 join，DO 中不再持有，此处留空由上层填充
        return v;
    }

    /** DO 列表 → VO 列表 */
    public List<MaterialVO> toVOList(List<MaterialDO> list) {
        if (list == null) {
            return null;
        }
        return list.stream().map(this::toVO).collect(Collectors.toList());
    }

    /** DTO → DO */
    public MaterialDO toDO(MaterialSaveDTO dto) {
        if (dto == null) {
            return null;
        }
        MaterialDO d = new MaterialDO();
        d.setId(dto.getId());
        d.setMaterialCode(dto.getMaterialCode());
        d.setMaterialName(dto.getMaterialName());
        d.setCategoryId(dto.getCategoryId());
        d.setSpec(dto.getSpec());
        d.setUnit(dto.getUnit());
        d.setPurchaseUnit(dto.getPurchaseUnit());
        d.setSafetyStock(dto.getSafetyStock());
        d.setIsPlate(dto.getIsPlate());
        d.setMaterialGrade(dto.getMaterialGrade());
        d.setThicknessMm(dto.getThicknessMm());
        d.setWidthMm(dto.getWidthMm());
        d.setLengthMm(dto.getLengthMm());
        d.setDensity(dto.getDensity());
        d.setUnitPrice(dto.getUnitPrice());
        d.setImageUrl(dto.getImageUrl());
        d.setRemark(dto.getRemark());
        return d;
    }
}
