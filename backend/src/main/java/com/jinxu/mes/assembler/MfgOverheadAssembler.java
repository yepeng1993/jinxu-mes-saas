package com.jinxu.mes.assembler;

import com.jinxu.mes.dto.MfgOverheadSaveDTO;
import com.jinxu.mes.entity.MfgOverheadDO;
import com.jinxu.mes.vo.MfgOverheadVO;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 制造费用 DO / DTO / VO 转换器
 */
@Component
public class MfgOverheadAssembler {

    /** 制造费用 DO → VO */
    public MfgOverheadVO toVO(MfgOverheadDO d) {
        if (d == null) {
            return null;
        }
        MfgOverheadVO v = new MfgOverheadVO();
        v.setId(d.getId());
        v.setTenantId(d.getTenantId());
        v.setCreatedAt(d.getCreatedAt());
        v.setUpdatedAt(d.getUpdatedAt());
        v.setIsDeleted(d.getIsDeleted());
        v.setPeriod(d.getPeriod());
        v.setCategory(d.getCategory());
        v.setAmount(d.getAmount());
        v.setAllocateRule(d.getAllocateRule());
        v.setRemark(d.getRemark());
        return v;
    }

    /** 制造费用 DO 列表 → VO 列表 */
    public List<MfgOverheadVO> toVOList(List<MfgOverheadDO> list) {
        if (list == null) {
            return null;
        }
        return list.stream().map(this::toVO).toList();
    }

    /** 制造费用 DTO → DO */
    public MfgOverheadDO toDO(MfgOverheadSaveDTO dto) {
        if (dto == null) {
            return null;
        }
        MfgOverheadDO d = new MfgOverheadDO();
        d.setId(dto.getId());
        d.setPeriod(dto.getPeriod());
        d.setCategory(dto.getCategory());
        d.setAmount(dto.getAmount());
        d.setAllocateRule(dto.getAllocateRule());
        d.setRemark(dto.getRemark());
        return d;
    }
}
