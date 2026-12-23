package com.jinxu.mes.assembler;

import com.jinxu.mes.dto.StockInCreateDTO;
import com.jinxu.mes.dto.StockInItemDTO;
import com.jinxu.mes.entity.StockInDO;
import com.jinxu.mes.entity.StockInItemDO;
import com.jinxu.mes.vo.StockInItemVO;
import com.jinxu.mes.vo.StockInVO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 入库单 DO / DTO / VO 转换器
 */
@Component
public class StockInAssembler {

    /** 请求 DTO → 单据头 DO（明细单独用 toItemDOList） */
    public StockInDO toDO(StockInCreateDTO dto) {
        if (dto == null) {
            return null;
        }
        StockInDO d = new StockInDO();
        d.setDocNo(dto.getDocNo());
        d.setDocType(dto.getDocType());
        d.setRefOrderNo(dto.getRefOrderNo());
        d.setWarehouseId(dto.getWarehouseId());
        d.setInDate(dto.getInDate());
        d.setRemark(dto.getRemark());
        return d;
    }

    /** 明细 DTO → DO */
    public StockInItemDO toItemDO(StockInItemDTO dto) {
        if (dto == null) {
            return null;
        }
        StockInItemDO d = new StockInItemDO();
        d.setMaterialId(dto.getMaterialId());
        d.setQuantity(dto.getQuantity());
        d.setQuantityTon(dto.getQuantityTon());
        d.setQuantitySheet(dto.getQuantitySheet());
        d.setUnitCost(dto.getUnitCost());
        d.setBatchNo(dto.getBatchNo());
        d.setLocationId(dto.getLocationId());
        return d;
    }

    public List<StockInItemDO> toItemDOList(List<StockInItemDTO> list) {
        if (list == null) {
            return null;
        }
        return list.stream().map(this::toItemDO).collect(Collectors.toList());
    }

    /** DO → VO（不含明细） */
    public StockInVO toVO(StockInDO d) {
        if (d == null) {
            return null;
        }
        StockInVO v = new StockInVO();
        v.setId(d.getId());
        v.setTenantId(d.getTenantId());
        v.setCreatedAt(d.getCreatedAt());
        v.setUpdatedAt(d.getUpdatedAt());
        v.setIsDeleted(d.getIsDeleted());
        v.setDocNo(d.getDocNo());
        v.setDocType(d.getDocType());
        v.setRefOrderNo(d.getRefOrderNo());
        v.setWarehouseId(d.getWarehouseId());
        v.setInDate(d.getInDate());
        v.setRemark(d.getRemark());
        v.setStatus(d.getStatus());
        v.setCreatedBy(d.getCreatedBy());
        return v;
    }

    /** DO → VO（含明细） */
    public StockInVO toVO(StockInDO d, List<StockInItemDO> items) {
        StockInVO v = toVO(d);
        if (v != null) {
            v.setItems(toItemVOList(items));
        }
        return v;
    }

    public List<StockInVO> toVOList(List<StockInDO> list) {
        if (list == null) {
            return null;
        }
        return list.stream().map(this::toVO).collect(Collectors.toList());
    }

    /** 明细 DO → VO */
    public StockInItemVO toItemVO(StockInItemDO d) {
        if (d == null) {
            return null;
        }
        StockInItemVO v = new StockInItemVO();
        v.setId(d.getId());
        v.setTenantId(d.getTenantId());
        v.setCreatedAt(d.getCreatedAt());
        v.setUpdatedAt(d.getUpdatedAt());
        v.setIsDeleted(d.getIsDeleted());
        v.setStockInId(d.getStockInId());
        v.setMaterialId(d.getMaterialId());
        v.setQuantity(d.getQuantity());
        v.setQuantityTon(d.getQuantityTon());
        v.setQuantitySheet(d.getQuantitySheet());
        v.setBatchNo(d.getBatchNo());
        v.setUnitCost(d.getUnitCost());
        v.setLocationId(d.getLocationId());
        v.setRemark(d.getRemark());
        return v;
    }

    public List<StockInItemVO> toItemVOList(List<StockInItemDO> list) {
        if (list == null) {
            return null;
        }
        return list.stream().map(this::toItemVO).collect(Collectors.toList());
    }
}
