package com.jinxu.mes.assembler;

import com.jinxu.mes.dto.MoldUsageSaveDTO;
import com.jinxu.mes.entity.MoldUsageDO;
import com.jinxu.mes.vo.MoldUsageVO;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 模具领用/归还 DO / DTO / VO 转换器
 */
@Component
public class MoldUsageAssembler {

    /** 领用 DO → VO */
    public MoldUsageVO toVO(MoldUsageDO d) {
        if (d == null) {
            return null;
        }
        MoldUsageVO v = new MoldUsageVO();
        v.setId(d.getId());
        v.setTenantId(d.getTenantId());
        v.setCreatedAt(d.getCreatedAt());
        v.setUpdatedAt(d.getUpdatedAt());
        v.setIsDeleted(d.getIsDeleted());
        v.setMoldId(d.getMoldId());
        v.setOrderId(d.getOrderId());
        v.setUserId(d.getUserId());
        v.setCheckOutAt(d.getCheckOutAt());
        v.setCheckInAt(d.getCheckInAt());
        v.setStrokeAdded(d.getStrokeAdded());
        v.setRemark(d.getRemark());
        return v;
    }

    /** 领用 DO 列表 → VO 列表 */
    public List<MoldUsageVO> toVOList(List<MoldUsageDO> list) {
        if (list == null) {
            return null;
        }
        return list.stream().map(this::toVO).toList();
    }

    /** 领用 DTO → DO */
    public MoldUsageDO toDO(MoldUsageSaveDTO dto) {
        if (dto == null) {
            return null;
        }
        MoldUsageDO d = new MoldUsageDO();
        d.setId(dto.getId());
        d.setMoldId(dto.getMoldId());
        d.setOrderId(dto.getOrderId());
        d.setUserId(dto.getUserId());
        d.setCheckOutAt(dto.getCheckOutAt());
        d.setCheckInAt(dto.getCheckInAt());
        d.setStrokeAdded(dto.getStrokeAdded());
        d.setRemark(dto.getRemark());
        return d;
    }
}
