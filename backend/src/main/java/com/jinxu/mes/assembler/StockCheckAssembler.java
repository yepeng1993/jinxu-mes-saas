package com.jinxu.mes.assembler;

import com.jinxu.mes.dto.StockCheckItemDTO;
import com.jinxu.mes.dto.StockCheckSaveDTO;
import com.jinxu.mes.entity.StockCheckDO;
import com.jinxu.mes.entity.StockCheckItemDO;
import com.jinxu.mes.vo.StockCheckItemVO;
import com.jinxu.mes.vo.StockCheckVO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 库存盘点单 DO / DTO / VO 转换器
 */
@Component
public class StockCheckAssembler {

    /** 请求 DTO → 单据头 DO（明细单独用 toItemDOList） */
    public StockCheckDO toDO(StockCheckSaveDTO dto) {
        if (dto == null) {
            return null;
        }
        StockCheckDO d = new StockCheckDO();
        d.setId(dto.getId());
        d.setCheckNo(dto.getCheckNo());
        d.setWarehouseId(dto.getWarehouseId());
        d.setCheckDate(dto.getCheckDate());
        d.setStatus(dto.getStatus());
        return d;
    }

    /** 明细 DTO → DO */
    public StockCheckItemDO toItemDO(StockCheckItemDTO dto) {
        if (dto == null) {
            return null;
        }
        StockCheckItemDO d = new StockCheckItemDO();
        d.setMaterialId(dto.getMaterialId());
        d.setSystemQty(dto.getSystemQty());
        d.setActualQty(dto.getActualQty());
        return d;
    }

    public List<StockCheckItemDO> toItemDOList(List<StockCheckItemDTO> list) {
        if (list == null) {
            return null;
        }
        return list.stream().map(this::toItemDO).collect(Collectors.toList());
    }

    /** DO → VO（不含明细） */
    public StockCheckVO toVO(StockCheckDO d) {
        if (d == null) {
            return null;
        }
        StockCheckVO v = new StockCheckVO();
        v.setId(d.getId());
        v.setTenantId(d.getTenantId());
        v.setCreatedAt(d.getCreatedAt());
        v.setCheckNo(d.getCheckNo());
        v.setWarehouseId(d.getWarehouseId());
        v.setCheckDate(d.getCheckDate());
        v.setStatus(d.getStatus());
        return v;
    }

    /** DO → VO（含明细） */
    public StockCheckVO toVO(StockCheckDO d, List<StockCheckItemDO> items) {
        StockCheckVO v = toVO(d);
        if (v != null) {
            v.setItems(toItemVOList(items));
        }
        return v;
    }

    public List<StockCheckVO> toVOList(List<StockCheckDO> list) {
        if (list == null) {
            return null;
        }
        return list.stream().map(this::toVO).collect(Collectors.toList());
    }

    /** 明细 DO → VO */
    public StockCheckItemVO toItemVO(StockCheckItemDO d) {
        if (d == null) {
            return null;
        }
        StockCheckItemVO v = new StockCheckItemVO();
        v.setId(d.getId());
        v.setCheckId(d.getCheckId());
        v.setMaterialId(d.getMaterialId());
        v.setSystemQty(d.getSystemQty());
        v.setActualQty(d.getActualQty());
        v.setDiffQty(d.getDiffQty());
        return v;
    }

    public List<StockCheckItemVO> toItemVOList(List<StockCheckItemDO> list) {
        if (list == null) {
            return null;
        }
        return list.stream().map(this::toItemVO).collect(Collectors.toList());
    }
}
