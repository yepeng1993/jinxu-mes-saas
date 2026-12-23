package com.jinxu.mes.assembler;

import com.jinxu.mes.dto.MoldSaveDTO;
import com.jinxu.mes.entity.MoldDO;
import com.jinxu.mes.vo.MoldOptionVO;
import com.jinxu.mes.vo.MoldVO;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 模具档案 DO / DTO / VO 转换器
 */
@Component
public class MoldAssembler {

    /** 模具 DO → VO（含冲次使用百分比） */
    public MoldVO toVO(MoldDO d) {
        if (d == null) {
            return null;
        }
        MoldVO v = new MoldVO();
        v.setId(d.getId());
        v.setTenantId(d.getTenantId());
        v.setCreatedAt(d.getCreatedAt());
        v.setUpdatedAt(d.getUpdatedAt());
        v.setIsDeleted(d.getIsDeleted());
        v.setMoldCode(d.getMoldCode());
        v.setMoldName(d.getMoldName());
        v.setProductId(d.getProductId());
        v.setType(d.getType());
        v.setWarningStroke(d.getWarningStroke());
        v.setMaxStroke(d.getMaxStroke());
        v.setCurrentStroke(d.getCurrentStroke());
        v.setStatus(d.getStatus());
        v.setLocation(d.getLocation());
        v.setPurchaseDate(d.getPurchaseDate());
        v.setRemark(d.getRemark());
        v.setStrokeUsagePct(strokeUsagePct(d.getCurrentStroke(), d.getMaxStroke()));
        return v;
    }

    /** 模具 DO 列表 → VO 列表 */
    public List<MoldVO> toVOList(List<MoldDO> list) {
        if (list == null) {
            return null;
        }
        return list.stream().map(this::toVO).toList();
    }

    /** 模具 DO → 下拉选项 VO */
    public MoldOptionVO toOptionVO(MoldDO d) {
        if (d == null) {
            return null;
        }
        MoldOptionVO v = new MoldOptionVO();
        v.setId(d.getId());
        v.setMoldCode(d.getMoldCode());
        v.setMoldName(d.getMoldName());
        return v;
    }

    /** 模具 DTO → DO */
    public MoldDO toDO(MoldSaveDTO dto) {
        if (dto == null) {
            return null;
        }
        MoldDO d = new MoldDO();
        d.setId(dto.getId());
        d.setMoldCode(dto.getMoldCode());
        d.setMoldName(dto.getMoldName());
        d.setProductId(dto.getProductId());
        d.setType(dto.getType());
        d.setWarningStroke(dto.getWarningStroke());
        d.setMaxStroke(dto.getMaxStroke());
        d.setCurrentStroke(dto.getCurrentStroke());
        d.setStatus(dto.getStatus());
        d.setLocation(dto.getLocation());
        d.setPurchaseDate(dto.getPurchaseDate());
        d.setRemark(dto.getRemark());
        return d;
    }

    /** 冲次使用百分比（0-100，无最大冲次返回 null） */
    private Integer strokeUsagePct(Long current, Long max) {
        if (current == null || max == null || max <= 0) {
            return null;
        }
        return (int) Math.min(100L, Math.round(current * 100.0 / max));
    }
}
