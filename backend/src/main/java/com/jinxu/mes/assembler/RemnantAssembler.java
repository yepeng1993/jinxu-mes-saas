package com.jinxu.mes.assembler;

import com.jinxu.mes.dto.RemnantCreateDTO;
import com.jinxu.mes.entity.RemnantDO;
import com.jinxu.mes.vo.RemnantVO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 余料 DO / DTO / VO 转换器
 */
@Component
public class RemnantAssembler {

    /** DO → VO */
    public RemnantVO toVO(RemnantDO d) {
        if (d == null) {
            return null;
        }
        RemnantVO v = new RemnantVO();
        v.setId(d.getId());
        v.setTenantId(d.getTenantId());
        v.setCreatedAt(d.getCreatedAt());
        v.setUpdatedAt(d.getUpdatedAt());
        v.setIsDeleted(d.getIsDeleted());
        v.setRemnantNo(d.getRemnantNo());
        v.setSourceOrderId(d.getSourceOrderId());
        v.setMaterialId(d.getMaterialId());
        v.setMaterialGrade(d.getMaterialGrade());
        v.setThicknessMm(d.getThicknessMm());
        v.setWidthMm(d.getWidthMm());
        v.setLengthMm(d.getLengthMm());
        v.setWeightKg(d.getWeightKg());
        v.setWarehouseId(d.getWarehouseId());
        v.setLocationId(d.getLocationId());
        v.setStatus(d.getStatus());
        v.setIsAutoGen(d.getIsAutoGen());
        v.setUsedByOutId(d.getUsedByOutId());
        v.setRemark(d.getRemark());
        // materialCode/materialName/sourceOrderNo/warehouseName 来自 join，DO 中已移除，留空由上层填充
        return v;
    }

    /** DO 列表 → VO 列表 */
    public List<RemnantVO> toVOList(List<RemnantDO> list) {
        if (list == null) {
            return null;
        }
        return list.stream().map(this::toVO).collect(Collectors.toList());
    }

    /** DTO → DO（仅映射前端可提交字段，其余由 service 落库时填充） */
    public RemnantDO toDO(RemnantCreateDTO dto) {
        if (dto == null) {
            return null;
        }
        RemnantDO d = new RemnantDO();
        d.setMaterialId(dto.getMaterialId());
        d.setSourceOrderId(dto.getSourceOrderId());
        d.setWidthMm(dto.getWidthMm());
        d.setLengthMm(dto.getLengthMm());
        d.setWarehouseId(dto.getWarehouseId());
        d.setLocationId(dto.getLocationId());
        d.setMaterialGrade(dto.getMaterialGrade());
        d.setThicknessMm(dto.getThicknessMm());
        d.setRemark(dto.getRemark());
        return d;
    }
}
