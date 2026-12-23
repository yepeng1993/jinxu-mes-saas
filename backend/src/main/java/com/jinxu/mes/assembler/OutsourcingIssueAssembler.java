package com.jinxu.mes.assembler;

import com.jinxu.mes.dto.OutsourcingIssueCreateDTO;
import com.jinxu.mes.dto.OutsourcingItemDTO;
import com.jinxu.mes.entity.OutsourcingIssueDO;
import com.jinxu.mes.entity.OutsourcingIssueItemDO;
import com.jinxu.mes.vo.OutsourcingIssueItemVO;
import com.jinxu.mes.vo.OutsourcingIssueVO;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 外协发料 DO / DTO / VO 转换器
 */
@Component
public class OutsourcingIssueAssembler {

    /** 单头 DO → VO（不含明细与关联展示字段） */
    public OutsourcingIssueVO toVO(OutsourcingIssueDO d) {
        if (d == null) return null;
        OutsourcingIssueVO vo = new OutsourcingIssueVO();
        vo.setId(d.getId());
        vo.setTenantId(d.getTenantId());
        vo.setCreatedAt(d.getCreatedAt());
        vo.setUpdatedAt(d.getUpdatedAt());
        vo.setIsDeleted(d.getIsDeleted());
        vo.setDocNo(d.getDocNo());
        vo.setOrderId(d.getOrderId());
        vo.setSupplierId(d.getSupplierId());
        vo.setIssueDate(d.getIssueDate());
        vo.setTotalQty(d.getTotalQty());
        vo.setRemark(d.getRemark());
        vo.setStatus(d.getStatus());
        return vo;
    }

    public List<OutsourcingIssueVO> toVOList(List<OutsourcingIssueDO> list) {
        if (list == null) return null;
        List<OutsourcingIssueVO> result = new ArrayList<>(list.size());
        for (OutsourcingIssueDO d : list) {
            result.add(toVO(d));
        }
        return result;
    }

    /** 明细 DO → 明细 VO */
    public OutsourcingIssueItemVO toItemVO(OutsourcingIssueItemDO d) {
        if (d == null) return null;
        OutsourcingIssueItemVO vo = new OutsourcingIssueItemVO();
        vo.setId(d.getId());
        vo.setIssueId(d.getIssueId());
        vo.setMaterialId(d.getMaterialId());
        vo.setQuantity(d.getQuantity());
        vo.setUnitCost(d.getUnitCost());
        vo.setAmount(d.getAmount());
        return vo;
    }

    public List<OutsourcingIssueItemVO> toItemVOList(List<OutsourcingIssueItemDO> list) {
        if (list == null) return null;
        List<OutsourcingIssueItemVO> result = new ArrayList<>(list.size());
        for (OutsourcingIssueItemDO d : list) {
            result.add(toItemVO(d));
        }
        return result;
    }

    /** 请求 DTO → DO（仅单头字段） */
    public OutsourcingIssueDO toDO(OutsourcingIssueCreateDTO dto) {
        if (dto == null) return null;
        OutsourcingIssueDO d = new OutsourcingIssueDO();
        d.setDocNo(dto.getDocNo());
        d.setOrderId(dto.getOrderId());
        d.setSupplierId(dto.getSupplierId());
        d.setIssueDate(dto.getIssueDate());
        d.setRemark(dto.getRemark());
        return d;
    }

    /** 明细请求项 → 明细 DO */
    public OutsourcingIssueItemDO toItemDO(OutsourcingItemDTO dto) {
        if (dto == null) return null;
        OutsourcingIssueItemDO d = new OutsourcingIssueItemDO();
        d.setMaterialId(dto.getMaterialId());
        d.setQuantity(dto.getQuantity());
        return d;
    }

    public List<OutsourcingIssueItemDO> toItemDOList(List<OutsourcingItemDTO> list) {
        if (list == null) return null;
        List<OutsourcingIssueItemDO> result = new ArrayList<>(list.size());
        for (OutsourcingItemDTO it : list) {
            result.add(toItemDO(it));
        }
        return result;
    }

    /** 填充明细 */
    public void fillItems(OutsourcingIssueVO vo, List<OutsourcingIssueItemDO> items) {
        if (vo != null) vo.setItems(toItemVOList(items));
    }

    /** 填充关联展示字段：工单号、供应商名称 */
    public void fillNames(List<OutsourcingIssueVO> list, Map<Long, String> orderNos, Map<Long, String> supplierNames) {
        if (list == null || list.isEmpty()) return;
        for (OutsourcingIssueVO vo : list) {
            if (vo.getOrderId() != null) vo.setOrderNo(orderNos.get(vo.getOrderId()));
            if (vo.getSupplierId() != null) vo.setSupplierName(supplierNames.get(vo.getSupplierId()));
        }
    }
}
