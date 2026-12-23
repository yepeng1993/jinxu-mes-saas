package com.jinxu.mes.assembler;

import com.jinxu.mes.dto.PurchaseOrderItemDTO;
import com.jinxu.mes.dto.PurchaseOrderSaveDTO;
import com.jinxu.mes.entity.MaterialDO;
import com.jinxu.mes.entity.PurchaseOrderDO;
import com.jinxu.mes.entity.PurchaseOrderItemDO;
import com.jinxu.mes.entity.SupplierDO;
import com.jinxu.mes.mapper.MaterialMapper;
import com.jinxu.mes.mapper.SupplierMapper;
import com.jinxu.mes.vo.PurchaseOrderItemVO;
import com.jinxu.mes.vo.PurchaseOrderVO;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 采购订单 DTO / DO / VO 转换器（负责解析供应商名称、物料编码与名称）
 */
@Component
@RequiredArgsConstructor
public class PurchaseOrderAssembler {

    private final SupplierMapper supplierMapper;
    private final MaterialMapper materialMapper;

    /**
     * 请求 DTO -> 单据头 DO（tenantId / createdBy 由 service 填充）
     */
    public PurchaseOrderDO toDO(PurchaseOrderSaveDTO dto) {
        PurchaseOrderDO po = new PurchaseOrderDO();
        BeanUtils.copyProperties(dto, po);
        return po;
    }

    /**
     * 请求 DTO 明细列表 -> 明细 DO 列表
     */
    public List<PurchaseOrderItemDO> toItemDOList(List<PurchaseOrderItemDTO> items) {
        List<PurchaseOrderItemDO> list = new ArrayList<>();
        if (items == null) {
            return list;
        }
        for (PurchaseOrderItemDTO dto : items) {
            PurchaseOrderItemDO po = new PurchaseOrderItemDO();
            BeanUtils.copyProperties(dto, po);
            list.add(po);
        }
        return list;
    }

    /**
     * 单据头 DO + 明细 DO 列表 -> VO
     */
    public PurchaseOrderVO toVO(PurchaseOrderDO po, List<PurchaseOrderItemDO> items) {
        PurchaseOrderVO vo = new PurchaseOrderVO();
        BeanUtils.copyProperties(po, vo);
        vo.setSupplierName(resolveSupplierName(po.getSupplierId()));
        vo.setItems(toItemVOList(items));
        return vo;
    }

    /**
     * 明细 DO 列表 -> VO 列表
     */
    public List<PurchaseOrderItemVO> toItemVOList(List<PurchaseOrderItemDO> items) {
        List<PurchaseOrderItemVO> list = new ArrayList<>();
        if (items == null) {
            return list;
        }
        for (PurchaseOrderItemDO po : items) {
            list.add(toItemVO(po));
        }
        return list;
    }

    private PurchaseOrderItemVO toItemVO(PurchaseOrderItemDO po) {
        PurchaseOrderItemVO vo = new PurchaseOrderItemVO();
        BeanUtils.copyProperties(po, vo);
        MaterialDO material = po.getMaterialId() == null ? null : materialMapper.selectById(po.getMaterialId());
        if (material != null) {
            vo.setMaterialCode(material.getMaterialCode());
            vo.setMaterialName(material.getMaterialName());
        }
        return vo;
    }

    private String resolveSupplierName(Long supplierId) {
        if (supplierId == null) {
            return null;
        }
        SupplierDO supplier = supplierMapper.selectById(supplierId);
        return supplier == null ? null : supplier.getSupplierName();
    }
}
