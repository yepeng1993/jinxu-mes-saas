package com.jinxu.mes.assembler;

import com.jinxu.mes.dto.WasteSaveDTO;
import com.jinxu.mes.entity.WasteDO;
import com.jinxu.mes.vo.WasteVO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 废料登记 DO / DTO / VO 转换器
 */
@Component
public class WasteAssembler {

    /** 请求 DTO → DO */
    public WasteDO toDO(WasteSaveDTO dto) {
        if (dto == null) {
            return null;
        }
        WasteDO d = new WasteDO();
        d.setId(dto.getId());
        d.setWasteNo(dto.getWasteNo());
        d.setOrderId(dto.getOrderId());
        d.setMaterialId(dto.getMaterialId());
        d.setRemnantId(dto.getRemnantId());
        d.setReason(dto.getReason());
        d.setQuantity(dto.getQuantity());
        d.setWeightKg(dto.getWeightKg());
        d.setRemark(dto.getRemark());
        return d;
    }

    /** DO → VO */
    public WasteVO toVO(WasteDO d) {
        if (d == null) {
            return null;
        }
        WasteVO v = new WasteVO();
        v.setId(d.getId());
        v.setTenantId(d.getTenantId());
        v.setCreatedAt(d.getCreatedAt());
        v.setUpdatedAt(d.getUpdatedAt());
        v.setIsDeleted(d.getIsDeleted());
        v.setWasteNo(d.getWasteNo());
        v.setOrderId(d.getOrderId());
        v.setMaterialId(d.getMaterialId());
        v.setRemnantId(d.getRemnantId());
        v.setReason(d.getReason());
        v.setQuantity(d.getQuantity());
        v.setWeightKg(d.getWeightKg());
        v.setRemark(d.getRemark());
        v.setCreatedBy(d.getCreatedBy());
        return v;
    }

    public List<WasteVO> toVOList(List<WasteDO> list) {
        if (list == null) {
            return null;
        }
        return list.stream().map(this::toVO).collect(Collectors.toList());
    }
}
