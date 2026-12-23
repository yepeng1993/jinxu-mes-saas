package com.jinxu.mes.assembler;

import com.jinxu.mes.dto.QCOrderSaveDTO;
import com.jinxu.mes.entity.QCOrderDO;
import com.jinxu.mes.vo.QCOrderVO;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 质检单 DO / DTO / VO 转换器
 */
@Component
public class QCOrderAssembler {

    /** 质检单 DO → VO */
    public QCOrderVO toVO(QCOrderDO d) {
        if (d == null) {
            return null;
        }
        QCOrderVO v = new QCOrderVO();
        v.setId(d.getId());
        v.setTenantId(d.getTenantId());
        v.setCreatedAt(d.getCreatedAt());
        v.setUpdatedAt(d.getUpdatedAt());
        v.setIsDeleted(d.getIsDeleted());
        v.setQcNo(d.getQcNo());
        v.setOrderId(d.getOrderId());
        v.setQcType(d.getQcType());
        v.setSampleQty(d.getSampleQty());
        v.setPassQty(d.getPassQty());
        v.setDefectQty(d.getDefectQty());
        v.setInspectorId(d.getInspectorId());
        v.setQcTime(d.getQcTime());
        v.setResult(d.getResult());
        v.setRemark(d.getRemark());
        return v;
    }

    /** 质检单 DO 列表 → VO 列表 */
    public List<QCOrderVO> toVOList(List<QCOrderDO> list) {
        if (list == null) {
            return null;
        }
        return list.stream().map(this::toVO).toList();
    }

    /** 质检单 DTO → DO */
    public QCOrderDO toDO(QCOrderSaveDTO dto) {
        if (dto == null) {
            return null;
        }
        QCOrderDO d = new QCOrderDO();
        d.setId(dto.getId());
        d.setQcNo(dto.getQcNo());
        d.setOrderId(dto.getOrderId());
        d.setQcType(dto.getQcType());
        d.setSampleQty(dto.getSampleQty());
        d.setPassQty(dto.getPassQty());
        d.setDefectQty(dto.getDefectQty());
        d.setInspectorId(dto.getInspectorId());
        d.setQcTime(dto.getQcTime());
        d.setResult(dto.getResult());
        d.setRemark(dto.getRemark());
        return d;
    }
}
