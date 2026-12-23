package com.jinxu.mes.assembler;

import com.jinxu.mes.dto.StockOutCreateDTO;
import com.jinxu.mes.dto.StockOutItemDTO;
import com.jinxu.mes.entity.StockOutDO;
import com.jinxu.mes.entity.StockOutItemDO;
import com.jinxu.mes.vo.StockOutItemVO;
import com.jinxu.mes.vo.StockOutVO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 领料出库单 DO / DTO / VO 转换器
 */
@Component
public class StockOutAssembler {

    /** 请求 DTO → 单据头 DO（明细单独用 toItemDOList） */
    public StockOutDO toDO(StockOutCreateDTO dto) {
        if (dto == null) {
            return null;
        }
        StockOutDO d = new StockOutDO();
        d.setDocNo(dto.getDocNo());
        d.setDocType(dto.getDocType());
        d.setRefOrderNo(dto.getRefOrderNo());
        d.setWarehouseId(dto.getWarehouseId());
        d.setOutDate(dto.getOutDate());
        d.setRemark(dto.getRemark());
        return d;
    }

    /** 明细 DTO → DO */
    public StockOutItemDO toItemDO(StockOutItemDTO dto) {
        if (dto == null) {
            return null;
        }
        StockOutItemDO d = new StockOutItemDO();
        d.setMaterialId(dto.getMaterialId());
        d.setRemnantId(dto.getRemnantId());
        d.setQuantity(dto.getQuantity());
        d.setBatchNo(dto.getBatchNo());
        d.setUnitCost(dto.getUnitCost());
        d.setLocationId(dto.getLocationId());
        return d;
    }

    public List<StockOutItemDO> toItemDOList(List<StockOutItemDTO> list) {
        if (list == null) {
            return null;
        }
        return list.stream().map(this::toItemDO).collect(Collectors.toList());
    }

    /** DO → VO（不含明细） */
    public StockOutVO toVO(StockOutDO d) {
        if (d == null) {
            return null;
        }
        StockOutVO v = new StockOutVO();
        v.setId(d.getId());
        v.setTenantId(d.getTenantId());
        v.setCreatedAt(d.getCreatedAt());
        v.setUpdatedAt(d.getUpdatedAt());
        v.setIsDeleted(d.getIsDeleted());
        v.setDocNo(d.getDocNo());
        v.setDocType(d.getDocType());
        v.setRefOrderNo(d.getRefOrderNo());
        v.setWarehouseId(d.getWarehouseId());
        v.setOutDate(d.getOutDate());
        v.setRemark(d.getRemark());
        v.setStatus(d.getStatus());
        v.setCreatedBy(d.getCreatedBy());
        return v;
    }

    /** DO → VO（含明细） */
    public StockOutVO toVO(StockOutDO d, List<StockOutItemDO> items) {
        StockOutVO v = toVO(d);
        if (v != null) {
            v.setItems(toItemVOList(items));
        }
        return v;
    }

    public List<StockOutVO> toVOList(List<StockOutDO> list) {
        if (list == null) {
            return null;
        }
        return list.stream().map(this::toVO).collect(Collectors.toList());
    }

    /** 明细 DO → VO */
    public StockOutItemVO toItemVO(StockOutItemDO d) {
        if (d == null) {
            return null;
        }
        StockOutItemVO v = new StockOutItemVO();
        v.setId(d.getId());
        v.setTenantId(d.getTenantId());
        v.setCreatedAt(d.getCreatedAt());
        v.setUpdatedAt(d.getUpdatedAt());
        v.setIsDeleted(d.getIsDeleted());
        v.setStockOutId(d.getStockOutId());
        v.setMaterialId(d.getMaterialId());
        v.setRemnantId(d.getRemnantId());
        v.setQuantity(d.getQuantity());
        v.setBatchNo(d.getBatchNo());
        v.setLocationId(d.getLocationId());
        v.setUnitCost(d.getUnitCost());
        v.setRemark(d.getRemark());
        return v;
    }

    public List<StockOutItemVO> toItemVOList(List<StockOutItemDO> list) {
        if (list == null) {
            return null;
        }
        return list.stream().map(this::toItemVO).collect(Collectors.toList());
    }
}
