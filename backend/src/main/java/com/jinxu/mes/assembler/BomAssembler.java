package com.jinxu.mes.assembler;

import com.jinxu.mes.dto.BomSaveDTO;
import com.jinxu.mes.entity.BomDO;
import com.jinxu.mes.vo.BomVO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * BOM DO / DTO / VO 转换器
 */
@Component
public class BomAssembler {

    /** 请求 DTO → DO */
    public BomDO toDO(BomSaveDTO dto) {
        if (dto == null) {
            return null;
        }
        BomDO d = new BomDO();
        d.setId(dto.getId());
        d.setProductId(dto.getProductId());
        d.setParentBomId(dto.getParentBomId());
        d.setMaterialId(dto.getMaterialId());
        d.setQuantity(dto.getQuantity());
        d.setScrapRate(dto.getScrapRate());
        d.setRemark(dto.getRemark());
        return d;
    }

    /** DO → VO */
    public BomVO toVO(BomDO d) {
        if (d == null) {
            return null;
        }
        BomVO v = new BomVO();
        v.setId(d.getId());
        v.setTenantId(d.getTenantId());
        v.setProductId(d.getProductId());
        v.setParentBomId(d.getParentBomId());
        v.setMaterialId(d.getMaterialId());
        v.setQuantity(d.getQuantity());
        v.setScrapRate(d.getScrapRate());
        v.setRemark(d.getRemark());
        return v;
    }

    public List<BomVO> toVOList(List<BomDO> list) {
        if (list == null) {
            return null;
        }
        return list.stream().map(this::toVO).collect(Collectors.toList());
    }
}
