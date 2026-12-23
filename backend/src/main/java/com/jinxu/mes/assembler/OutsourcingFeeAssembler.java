package com.jinxu.mes.assembler;

import com.jinxu.mes.dto.OutsourcingFeeCreateDTO;
import com.jinxu.mes.entity.OutsourcingFeeAllocationDO;
import com.jinxu.mes.entity.OutsourcingFeeDO;
import com.jinxu.mes.vo.OutsourcingFeeAllocationVO;
import com.jinxu.mes.vo.OutsourcingFeeVO;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 外协费用 DO / DTO / VO 转换器
 */
@Component
public class OutsourcingFeeAssembler {

    /** 费用单 DO → VO */
    public OutsourcingFeeVO toVO(OutsourcingFeeDO d) {
        if (d == null) return null;
        OutsourcingFeeVO vo = new OutsourcingFeeVO();
        vo.setId(d.getId());
        vo.setTenantId(d.getTenantId());
        vo.setCreatedAt(d.getCreatedAt());
        vo.setUpdatedAt(d.getUpdatedAt());
        vo.setIsDeleted(d.getIsDeleted());
        vo.setFeeNo(d.getFeeNo());
        vo.setSupplierId(d.getSupplierId());
        vo.setProcessId(d.getProcessId());
        vo.setFeeDate(d.getFeeDate());
        vo.setTotalAmount(d.getTotalAmount());
        vo.setSettleMethod(d.getSettleMethod());
        vo.setIsAllocated(d.getIsAllocated());
        vo.setRemark(d.getRemark());
        return vo;
    }

    public List<OutsourcingFeeVO> toVOList(List<OutsourcingFeeDO> list) {
        if (list == null) return null;
        List<OutsourcingFeeVO> result = new ArrayList<>(list.size());
        for (OutsourcingFeeDO d : list) {
            result.add(toVO(d));
        }
        return result;
    }

    /** 分摊记录 DO → VO */
    public OutsourcingFeeAllocationVO toAllocationVO(OutsourcingFeeAllocationDO d) {
        if (d == null) return null;
        OutsourcingFeeAllocationVO vo = new OutsourcingFeeAllocationVO();
        vo.setId(d.getId());
        vo.setTenantId(d.getTenantId());
        vo.setFeeId(d.getFeeId());
        vo.setOrderId(d.getOrderId());
        vo.setRatio(d.getRatio());
        vo.setAmount(d.getAmount());
        vo.setCreatedAt(d.getCreatedAt());
        return vo;
    }

    public List<OutsourcingFeeAllocationVO> toAllocationVOList(List<OutsourcingFeeAllocationDO> list) {
        if (list == null) return null;
        List<OutsourcingFeeAllocationVO> result = new ArrayList<>(list.size());
        for (OutsourcingFeeAllocationDO d : list) {
            result.add(toAllocationVO(d));
        }
        return result;
    }

    /** 请求 DTO → DO */
    public OutsourcingFeeDO toDO(OutsourcingFeeCreateDTO dto) {
        if (dto == null) return null;
        OutsourcingFeeDO d = new OutsourcingFeeDO();
        d.setSupplierId(dto.getSupplierId());
        d.setProcessId(dto.getProcessId());
        d.setFeeDate(dto.getFeeDate());
        d.setTotalAmount(dto.getTotalAmount());
        d.setSettleMethod(dto.getSettleMethod());
        d.setRemark(dto.getRemark());
        return d;
    }

    /** 填充关联展示字段：供应商名称、工序名称 */
    public void fillNames(List<OutsourcingFeeVO> list, Map<Long, String> supplierNames, Map<Long, String> processNames) {
        if (list == null || list.isEmpty()) return;
        for (OutsourcingFeeVO vo : list) {
            if (vo.getSupplierId() != null) vo.setSupplierName(supplierNames.get(vo.getSupplierId()));
            if (vo.getProcessId() != null) vo.setProcessName(processNames.get(vo.getProcessId()));
        }
    }

    /** 填充分摊记录的工单号 */
    public void fillOrderNo(List<OutsourcingFeeAllocationVO> list, Map<Long, String> orderNos) {
        if (list == null || list.isEmpty()) return;
        for (OutsourcingFeeAllocationVO vo : list) {
            if (vo.getOrderId() != null) vo.setOrderNo(orderNos.get(vo.getOrderId()));
        }
    }
}
