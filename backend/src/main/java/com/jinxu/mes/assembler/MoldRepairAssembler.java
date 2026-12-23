package com.jinxu.mes.assembler;

import com.jinxu.mes.dto.MoldRepairSaveDTO;
import com.jinxu.mes.entity.MoldRepairDO;
import com.jinxu.mes.vo.MoldRepairVO;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 修模记录 DO / DTO / VO 转换器
 */
@Component
public class MoldRepairAssembler {

    /** 修模 DO → VO */
    public MoldRepairVO toVO(MoldRepairDO d) {
        if (d == null) {
            return null;
        }
        MoldRepairVO v = new MoldRepairVO();
        v.setId(d.getId());
        v.setTenantId(d.getTenantId());
        v.setCreatedAt(d.getCreatedAt());
        v.setUpdatedAt(d.getUpdatedAt());
        v.setIsDeleted(d.getIsDeleted());
        v.setMoldId(d.getMoldId());
        v.setRepairDate(d.getRepairDate());
        v.setRepairContent(d.getRepairContent());
        v.setRepairCost(d.getRepairCost());
        v.setDoneAt(d.getDoneAt());
        v.setRemark(d.getRemark());
        return v;
    }

    /** 修模 DO 列表 → VO 列表 */
    public List<MoldRepairVO> toVOList(List<MoldRepairDO> list) {
        if (list == null) {
            return null;
        }
        return list.stream().map(this::toVO).toList();
    }

    /** 修模 DTO → DO */
    public MoldRepairDO toDO(MoldRepairSaveDTO dto) {
        if (dto == null) {
            return null;
        }
        MoldRepairDO d = new MoldRepairDO();
        d.setId(dto.getId());
        d.setMoldId(dto.getMoldId());
        d.setRepairDate(dto.getRepairDate());
        d.setRepairContent(dto.getRepairContent());
        d.setRepairCost(dto.getRepairCost());
        d.setDoneAt(dto.getDoneAt());
        d.setRemark(dto.getRemark());
        return d;
    }
}
