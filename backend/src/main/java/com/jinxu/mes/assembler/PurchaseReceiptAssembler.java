package com.jinxu.mes.assembler;

import com.jinxu.mes.dto.PurchaseReceiptItemDTO;
import com.jinxu.mes.dto.PurchaseReceiptSaveDTO;
import com.jinxu.mes.entity.MaterialDO;
import com.jinxu.mes.entity.PurchaseOrderDO;
import com.jinxu.mes.entity.PurchaseReceiptDO;
import com.jinxu.mes.entity.PurchaseReceiptItemDO;
import com.jinxu.mes.entity.SupplierDO;
import com.jinxu.mes.entity.WarehouseDO;
import com.jinxu.mes.mapper.MaterialMapper;
import com.jinxu.mes.mapper.PurchaseOrderMapper;
import com.jinxu.mes.mapper.SupplierMapper;
import com.jinxu.mes.mapper.WarehouseMapper;
import com.jinxu.mes.vo.PurchaseReceiptItemVO;
import com.jinxu.mes.vo.PurchaseReceiptVO;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 采购入库 DTO / DO / VO 转换器（负责解析供应商名称、仓库名称、关联采购单号、物料编码与名称）
 */
@Component
@RequiredArgsConstructor
public class PurchaseReceiptAssembler {

    private final SupplierMapper supplierMapper;
    private final WarehouseMapper warehouseMapper;
    private final MaterialMapper materialMapper;
    private final PurchaseOrderMapper purchaseOrderMapper;

    /**
     * 请求 DTO -> 单据头 DO（tenantId / createdBy 由 service 填充）
     */
    public PurchaseReceiptDO toDO(PurchaseReceiptSaveDTO dto) {
        PurchaseReceiptDO po = new PurchaseReceiptDO();
        BeanUtils.copyProperties(dto, po);
        return po;
    }

    /**
     * 请求 DTO 明细列表 -> 明细 DO 列表
     */
    public List<PurchaseReceiptItemDO> toItemDOList(List<PurchaseReceiptItemDTO> items) {
        List<PurchaseReceiptItemDO> list = new ArrayList<>();
        if (items == null) {
            return list;
        }
        for (PurchaseReceiptItemDTO dto : items) {
            PurchaseReceiptItemDO po = new PurchaseReceiptItemDO();
            BeanUtils.copyProperties(dto, po);
            list.add(po);
        }
        return list;
    }

    /**
     * 单据头 DO + 明细 DO 列表 -> VO
     */
    public PurchaseReceiptVO toVO(PurchaseReceiptDO po, List<PurchaseReceiptItemDO> items) {
        PurchaseReceiptVO vo = new PurchaseReceiptVO();
        BeanUtils.copyProperties(po, vo);
        vo.setSupplierName(resolveSupplierName(po.getSupplierId()));
        vo.setWarehouseName(resolveWarehouseName(po.getWarehouseId()));
        vo.setPurchaseOrderNo(resolvePurchaseOrderNo(po.getPurchaseOrderId()));
        vo.setItems(toItemVOList(items));
        return vo;
    }

    /**
     * 明细 DO 列表 -> VO 列表
     */
    public List<PurchaseReceiptItemVO> toItemVOList(List<PurchaseReceiptItemDO> items) {
        List<PurchaseReceiptItemVO> list = new ArrayList<>();
        if (items == null) {
            return list;
        }
        for (PurchaseReceiptItemDO po : items) {
            list.add(toItemVO(po));
        }
        return list;
    }

    private PurchaseReceiptItemVO toItemVO(PurchaseReceiptItemDO po) {
        PurchaseReceiptItemVO vo = new PurchaseReceiptItemVO();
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

    private String resolveWarehouseName(Long warehouseId) {
        if (warehouseId == null) {
            return null;
        }
        WarehouseDO warehouse = warehouseMapper.selectById(warehouseId);
        return warehouse == null ? null : warehouse.getWarehouseName();
    }

    private String resolvePurchaseOrderNo(Long purchaseOrderId) {
        if (purchaseOrderId == null) {
            return null;
        }
        PurchaseOrderDO order = purchaseOrderMapper.selectById(purchaseOrderId);
        return order == null ? null : order.getOrderNo();
    }
}
