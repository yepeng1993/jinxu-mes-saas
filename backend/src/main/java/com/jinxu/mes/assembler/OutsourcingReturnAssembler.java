package com.jinxu.mes.assembler;

import com.jinxu.mes.dto.OutsourcingItemDTO;
import com.jinxu.mes.dto.OutsourcingReturnCreateDTO;
import com.jinxu.mes.entity.OutsourcingReturnDO;
import com.jinxu.mes.entity.OutsourcingReturnItemDO;
import com.jinxu.mes.vo.OutsourcingReturnItemVO;
import com.jinxu.mes.vo.OutsourcingReturnVO;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 外协回料 DO / DTO / VO 转换器
 */
@Component
public class OutsourcingReturnAssembler {

    /** 单头 DO → VO（不含明细、损耗与关联展示字段） */
    public OutsourcingReturnVO toVO(OutsourcingReturnDO d) {
        if (d == null) return null;
        OutsourcingReturnVO vo = new OutsourcingReturnVO();
        vo.setId(d.getId());
        vo.setTenantId(d.getTenantId());
        vo.setCreatedAt(d.getCreatedAt());
        vo.setUpdatedAt(d.getUpdatedAt());
        vo.setIsDeleted(d.getIsDeleted());
        vo.setDocNo(d.getDocNo());
        vo.setIssueId(d.getIssueId());
        vo.setOrderId(d.getOrderId());
        vo.setSupplierId(d.getSupplierId());
        vo.setReturnDate(d.getReturnDate());
        vo.setTotalQty(d.getTotalQty());
        vo.setRemark(d.getRemark());
        vo.setStatus(d.getStatus());
        return vo;
    }

    public List<OutsourcingReturnVO> toVOList(List<OutsourcingReturnDO> list) {
        if (list == null) return null;
        List<OutsourcingReturnVO> result = new ArrayList<>(list.size());
        for (OutsourcingReturnDO d : list) {
            result.add(toVO(d));
        }
        return result;
    }

    /** 明细 DO → 明细 VO */
    public OutsourcingReturnItemVO toItemVO(OutsourcingReturnItemDO d) {
        if (d == null) return null;
        OutsourcingReturnItemVO vo = new OutsourcingReturnItemVO();
        vo.setId(d.getId());
        vo.setReturnId(d.getReturnId());
        vo.setMaterialId(d.getMaterialId());
        vo.setQuantity(d.getQuantity());
        vo.setRemark(d.getRemark());
        return vo;
    }

    public List<OutsourcingReturnItemVO> toItemVOList(List<OutsourcingReturnItemDO> list) {
        if (list == null) return null;
        List<OutsourcingReturnItemVO> result = new ArrayList<>(list.size());
        for (OutsourcingReturnItemDO d : list) {
            result.add(toItemVO(d));
        }
        return result;
    }

    /** 请求 DTO → DO（仅单头字段） */
    public OutsourcingReturnDO toDO(OutsourcingReturnCreateDTO dto) {
        if (dto == null) return null;
        OutsourcingReturnDO d = new OutsourcingReturnDO();
        d.setDocNo(dto.getDocNo());
        d.setIssueId(dto.getIssueId());
        d.setOrderId(dto.getOrderId());
        d.setSupplierId(dto.getSupplierId());
        d.setReturnDate(dto.getReturnDate());
        d.setRemark(dto.getRemark());
        return d;
    }

    /** 明细请求项 → 明细 DO */
    public OutsourcingReturnItemDO toItemDO(OutsourcingItemDTO dto) {
        if (dto == null) return null;
        OutsourcingReturnItemDO d = new OutsourcingReturnItemDO();
        d.setMaterialId(dto.getMaterialId());
        d.setQuantity(dto.getQuantity());
        return d;
    }

    public List<OutsourcingReturnItemDO> toItemDOList(List<OutsourcingItemDTO> list) {
        if (list == null) return null;
        List<OutsourcingReturnItemDO> result = new ArrayList<>(list.size());
        for (OutsourcingItemDTO it : list) {
            result.add(toItemDO(it));
        }
        return result;
    }

    /** 填充明细 */
    public void fillItems(OutsourcingReturnVO vo, List<OutsourcingReturnItemDO> items) {
        if (vo != null) vo.setItems(toItemVOList(items));
    }

    /** 填充损耗（该发料单发料数量 − 已回料数量） */
    public void setLossQty(OutsourcingReturnVO vo, BigDecimal lossQty) {
        if (vo != null) vo.setLossQty(lossQty);
    }

    /** 填充关联展示字段：发料单号、工单号、供应商名称 */
    public void fillNames(List<OutsourcingReturnVO> list, Map<Long, String> issueNos,
                          Map<Long, String> orderNos, Map<Long, String> supplierNames) {
        if (list == null || list.isEmpty()) return;
        for (OutsourcingReturnVO vo : list) {
            if (vo.getIssueId() != null) vo.setIssueNo(issueNos.get(vo.getIssueId()));
            if (vo.getOrderId() != null) vo.setOrderNo(orderNos.get(vo.getOrderId()));
            if (vo.getSupplierId() != null) vo.setSupplierName(supplierNames.get(vo.getSupplierId()));
        }
    }
}
