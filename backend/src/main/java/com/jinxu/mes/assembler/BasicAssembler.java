package com.jinxu.mes.assembler;

import com.jinxu.mes.dto.CustomerSaveDTO;
import com.jinxu.mes.dto.ProcessSaveDTO;
import com.jinxu.mes.dto.ProductSaveDTO;
import com.jinxu.mes.dto.SupplierSaveDTO;
import com.jinxu.mes.dto.WarehouseSaveDTO;
import com.jinxu.mes.entity.CustomerDO;
import com.jinxu.mes.entity.ProcessDO;
import com.jinxu.mes.entity.ProductDO;
import com.jinxu.mes.entity.SupplierDO;
import com.jinxu.mes.entity.WarehouseDO;
import com.jinxu.mes.vo.CustomerVO;
import com.jinxu.mes.vo.ProcessVO;
import com.jinxu.mes.vo.ProductVO;
import com.jinxu.mes.vo.SupplierVO;
import com.jinxu.mes.vo.WarehouseVO;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 基础资料 DO / DTO / VO 转换器（下拉 + 管理端 CRUD 共用）
 */
@Component
public class BasicAssembler {

    /* ==================== 仓库 ==================== */

    /** 仓库 DO → VO */
    public WarehouseVO toWarehouseVO(WarehouseDO s) {
        if (s == null) {
            return null;
        }
        WarehouseVO vo = new WarehouseVO();
        vo.setId(s.getId());
        vo.setTenantId(s.getTenantId());
        vo.setCreatedAt(s.getCreatedAt());
        vo.setUpdatedAt(s.getUpdatedAt());
        vo.setIsDeleted(s.getIsDeleted());
        vo.setWarehouseCode(s.getWarehouseCode());
        vo.setWarehouseName(s.getWarehouseName());
        vo.setWarehouseType(s.getWarehouseType());
        vo.setAddress(s.getAddress());
        vo.setManagerId(s.getManagerId());
        return vo;
    }

    /** 仓库 DO 列表 → VO 列表 */
    public List<WarehouseVO> toWarehouseVOList(List<WarehouseDO> sources) {
        List<WarehouseVO> list = new ArrayList<>(sources.size());
        for (WarehouseDO s : sources) {
            list.add(toWarehouseVO(s));
        }
        return list;
    }

    /** 仓库 DTO → DO */
    public WarehouseDO toWarehouseDO(WarehouseSaveDTO dto) {
        if (dto == null) {
            return null;
        }
        WarehouseDO d = new WarehouseDO();
        d.setId(dto.getId());
        d.setWarehouseCode(dto.getWarehouseCode());
        d.setWarehouseName(dto.getWarehouseName());
        d.setWarehouseType(dto.getWarehouseType());
        d.setAddress(dto.getAddress());
        d.setManagerId(dto.getManagerId());
        return d;
    }

    /* ==================== 供应商 ==================== */

    /** 供应商 DO → VO */
    public SupplierVO toSupplierVO(SupplierDO s) {
        if (s == null) {
            return null;
        }
        SupplierVO vo = new SupplierVO();
        vo.setId(s.getId());
        vo.setTenantId(s.getTenantId());
        vo.setCreatedAt(s.getCreatedAt());
        vo.setUpdatedAt(s.getUpdatedAt());
        vo.setIsDeleted(s.getIsDeleted());
        vo.setSupplierCode(s.getSupplierCode());
        vo.setSupplierName(s.getSupplierName());
        vo.setContactName(s.getContactName());
        vo.setContactPhone(s.getContactPhone());
        vo.setContactEmail(s.getContactEmail());
        vo.setAddress(s.getAddress());
        vo.setSupplyType(s.getSupplyType());
        vo.setRemark(s.getRemark());
        return vo;
    }

    /** 供应商 DO 列表 → VO 列表 */
    public List<SupplierVO> toSupplierVOList(List<SupplierDO> sources) {
        List<SupplierVO> list = new ArrayList<>(sources.size());
        for (SupplierDO s : sources) {
            list.add(toSupplierVO(s));
        }
        return list;
    }

    /** 供应商 DTO → DO */
    public SupplierDO toSupplierDO(SupplierSaveDTO dto) {
        if (dto == null) {
            return null;
        }
        SupplierDO d = new SupplierDO();
        d.setId(dto.getId());
        d.setSupplierCode(dto.getSupplierCode());
        d.setSupplierName(dto.getSupplierName());
        d.setContactName(dto.getContactName());
        d.setContactPhone(dto.getContactPhone());
        d.setContactEmail(dto.getContactEmail());
        d.setAddress(dto.getAddress());
        d.setSupplyType(dto.getSupplyType());
        d.setRemark(dto.getRemark());
        return d;
    }

    /* ==================== 工序 ==================== */

    /** 工序 DO → VO */
    public ProcessVO toProcessVO(ProcessDO s) {
        if (s == null) {
            return null;
        }
        ProcessVO vo = new ProcessVO();
        vo.setId(s.getId());
        vo.setTenantId(s.getTenantId());
        vo.setCreatedAt(s.getCreatedAt());
        vo.setUpdatedAt(s.getUpdatedAt());
        vo.setIsDeleted(s.getIsDeleted());
        vo.setProcessCode(s.getProcessCode());
        vo.setProcessName(s.getProcessName());
        vo.setUnitPrice(s.getUnitPrice());
        vo.setStandardTime(s.getStandardTime());
        vo.setIsOutsource(s.getIsOutsource());
        vo.setRemark(s.getRemark());
        return vo;
    }

    /** 工序 DO 列表 → VO 列表 */
    public List<ProcessVO> toProcessVOList(List<ProcessDO> sources) {
        List<ProcessVO> list = new ArrayList<>(sources.size());
        for (ProcessDO s : sources) {
            list.add(toProcessVO(s));
        }
        return list;
    }

    /** 工序 DTO → DO */
    public ProcessDO toProcessDO(ProcessSaveDTO dto) {
        if (dto == null) {
            return null;
        }
        ProcessDO d = new ProcessDO();
        d.setId(dto.getId());
        d.setProcessCode(dto.getProcessCode());
        d.setProcessName(dto.getProcessName());
        d.setUnitPrice(dto.getUnitPrice());
        d.setStandardTime(dto.getStandardTime());
        d.setIsOutsource(dto.getIsOutsource());
        d.setRemark(dto.getRemark());
        return d;
    }

    /* ==================== 产品 ==================== */

    /** 产品 DO → VO */
    public ProductVO toProductVO(ProductDO s) {
        if (s == null) {
            return null;
        }
        ProductVO vo = new ProductVO();
        vo.setId(s.getId());
        vo.setTenantId(s.getTenantId());
        vo.setCreatedAt(s.getCreatedAt());
        vo.setUpdatedAt(s.getUpdatedAt());
        vo.setIsDeleted(s.getIsDeleted());
        vo.setProductCode(s.getProductCode());
        vo.setProductName(s.getProductName());
        vo.setSpec(s.getSpec());
        vo.setCategory(s.getCategory());
        vo.setUnit(s.getUnit());
        vo.setImageUrl(s.getImageUrl());
        vo.setRemark(s.getRemark());
        return vo;
    }

    /** 产品 DO 列表 → VO 列表 */
    public List<ProductVO> toProductVOList(List<ProductDO> sources) {
        List<ProductVO> list = new ArrayList<>(sources.size());
        for (ProductDO s : sources) {
            list.add(toProductVO(s));
        }
        return list;
    }

    /** 产品 DTO → DO */
    public ProductDO toProductDO(ProductSaveDTO dto) {
        if (dto == null) {
            return null;
        }
        ProductDO d = new ProductDO();
        d.setId(dto.getId());
        d.setProductCode(dto.getProductCode());
        d.setProductName(dto.getProductName());
        d.setSpec(dto.getSpec());
        d.setCategory(dto.getCategory());
        d.setUnit(dto.getUnit());
        d.setImageUrl(dto.getImageUrl());
        d.setRemark(dto.getRemark());
        return d;
    }

    /* ==================== 客户 ==================== */

    /** 客户 DO → VO */
    public CustomerVO toCustomerVO(CustomerDO s) {
        if (s == null) {
            return null;
        }
        CustomerVO vo = new CustomerVO();
        vo.setId(s.getId());
        vo.setTenantId(s.getTenantId());
        vo.setCreatedAt(s.getCreatedAt());
        vo.setUpdatedAt(s.getUpdatedAt());
        vo.setIsDeleted(s.getIsDeleted());
        vo.setCustomerCode(s.getCustomerCode());
        vo.setCustomerName(s.getCustomerName());
        vo.setContactName(s.getContactName());
        vo.setContactPhone(s.getContactPhone());
        vo.setContactEmail(s.getContactEmail());
        vo.setAddress(s.getAddress());
        vo.setSettleMethod(s.getSettleMethod());
        vo.setTaxNo(s.getTaxNo());
        vo.setRemark(s.getRemark());
        return vo;
    }

    /** 客户 DO 列表 → VO 列表 */
    public List<CustomerVO> toCustomerVOList(List<CustomerDO> sources) {
        List<CustomerVO> list = new ArrayList<>(sources.size());
        for (CustomerDO s : sources) {
            list.add(toCustomerVO(s));
        }
        return list;
    }

    /** 客户 DTO → DO */
    public CustomerDO toCustomerDO(CustomerSaveDTO dto) {
        if (dto == null) {
            return null;
        }
        CustomerDO d = new CustomerDO();
        d.setId(dto.getId());
        d.setCustomerCode(dto.getCustomerCode());
        d.setCustomerName(dto.getCustomerName());
        d.setContactName(dto.getContactName());
        d.setContactPhone(dto.getContactPhone());
        d.setContactEmail(dto.getContactEmail());
        d.setAddress(dto.getAddress());
        d.setSettleMethod(dto.getSettleMethod());
        d.setTaxNo(dto.getTaxNo());
        d.setRemark(dto.getRemark());
        return d;
    }
}
