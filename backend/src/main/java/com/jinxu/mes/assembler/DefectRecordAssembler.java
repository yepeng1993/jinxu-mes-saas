package com.jinxu.mes.assembler;

import com.jinxu.mes.dto.DefectRecordSaveDTO;
import com.jinxu.mes.entity.DefectRecordDO;
import com.jinxu.mes.vo.DefectRecordVO;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 不良记录 DO / DTO / VO 转换器
 */
@Component
public class DefectRecordAssembler {

    /** 不良记录 DO → VO */
    public DefectRecordVO toVO(DefectRecordDO d) {
        if (d == null) {
            return null;
        }
        DefectRecordVO v = new DefectRecordVO();
        v.setId(d.getId());
        v.setTenantId(d.getTenantId());
        v.setCreatedAt(d.getCreatedAt());
        v.setUpdatedAt(d.getUpdatedAt());
        v.setIsDeleted(d.getIsDeleted());
        v.setQcOrderId(d.getQcOrderId());
        v.setOrderId(d.getOrderId());
        v.setDefectReasonId(d.getDefectReasonId());
        v.setDefectDesc(d.getDefectDesc());
        v.setDefectQty(d.getDefectQty());
        v.setImageUrls(d.getImageUrls());
        v.setReporterId(d.getReporterId());
        v.setReportTime(d.getReportTime());
        v.setBatchNo(d.getBatchNo());
        v.setSnCode(d.getSnCode());
        return v;
    }

    /** 不良记录 DO 列表 → VO 列表 */
    public List<DefectRecordVO> toVOList(List<DefectRecordDO> list) {
        if (list == null) {
            return null;
        }
        return list.stream().map(this::toVO).toList();
    }

    /** 不良记录 DTO → DO */
    public DefectRecordDO toDO(DefectRecordSaveDTO dto) {
        if (dto == null) {
            return null;
        }
        DefectRecordDO d = new DefectRecordDO();
        d.setId(dto.getId());
        d.setQcOrderId(dto.getQcOrderId());
        d.setOrderId(dto.getOrderId());
        d.setDefectReasonId(dto.getDefectReasonId());
        d.setDefectDesc(dto.getDefectDesc());
        d.setDefectQty(dto.getDefectQty());
        d.setImageUrls(dto.getImageUrls());
        d.setReporterId(dto.getReporterId());
        d.setReportTime(dto.getReportTime());
        d.setBatchNo(dto.getBatchNo());
        d.setSnCode(dto.getSnCode());
        return d;
    }
}
