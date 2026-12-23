package com.jinxu.mes.assembler;

import com.jinxu.mes.vo.StockAvailableVO;
import com.jinxu.mes.vo.StockVO;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** 实时库存转换器（JdbcTemplate 查询行 → VO） */
@Component
public class StockAssembler {

    /** 分页行 Map → VO */
    public StockVO toVO(Map<String, Object> row) {
        if (row == null) {
            return null;
        }
        StockVO v = new StockVO();
        v.setId(asLong(row.get("id")));
        v.setWarehouseId(asLong(row.get("warehouseId")));
        v.setLocationId(asLong(row.get("locationId")));
        v.setMaterialId(asLong(row.get("materialId")));
        v.setBatchNo(asString(row.get("batchNo")));
        v.setQuantity(asDecimal(row.get("quantity")));
        v.setQuantityTon(asDecimal(row.get("quantityTon")));
        v.setQuantitySheet(asDecimal(row.get("quantitySheet")));
        v.setAvgUnitCost(asDecimal(row.get("avgUnitCost")));
        v.setLastUpdateAt(asLocalDateTime(row.get("lastUpdateAt")));
        v.setMaterialCode(asString(row.get("materialCode")));
        v.setMaterialName(asString(row.get("materialName")));
        v.setSpec(asString(row.get("spec")));
        v.setUnit(asString(row.get("unit")));
        v.setIsPlate(asBoolean(row.get("isPlate")));
        v.setSheetWeight(asDecimal(row.get("sheetWeight")));
        v.setTonToSheet(asDecimal(row.get("tonToSheet")));
        v.setWarehouseName(asString(row.get("warehouseName")));
        return v;
    }

    public List<StockVO> toVOList(List<Map<String, Object>> rows) {
        if (rows == null) {
            return null;
        }
        List<StockVO> r = new ArrayList<>(rows.size());
        for (Map<String, Object> row : rows) {
            r.add(toVO(row));
        }
        return r;
    }

    /** 可用量查询行 Map → VO（materialId/warehouseId 由调用方补充） */
    public StockAvailableVO toAvailableVO(Map<String, Object> row) {
        if (row == null) {
            return null;
        }
        StockAvailableVO v = new StockAvailableVO();
        v.setQuantity(asDecimal(row.get("quantity")));
        v.setQuantityTon(asDecimal(row.get("quantityTon")));
        v.setQuantitySheet(asDecimal(row.get("quantitySheet")));
        v.setAmount(asDecimal(row.get("amount")));
        v.setMaterialCode(asString(row.get("materialCode")));
        v.setMaterialName(asString(row.get("materialName")));
        v.setUnit(asString(row.get("unit")));
        v.setIsPlate(asBoolean(row.get("isPlate")));
        v.setSheetWeight(asDecimal(row.get("sheetWeight")));
        v.setTonToSheet(asDecimal(row.get("tonToSheet")));
        return v;
    }

    /** 物料不存在时的 0 值对象 */
    public StockAvailableVO toZeroAvailableVO(Long materialId, Long warehouseId) {
        StockAvailableVO v = new StockAvailableVO();
        v.setMaterialId(materialId);
        v.setWarehouseId(warehouseId);
        v.setQuantity(BigDecimal.ZERO);
        v.setQuantityTon(BigDecimal.ZERO);
        v.setQuantitySheet(BigDecimal.ZERO);
        v.setAmount(BigDecimal.ZERO);
        return v;
    }

    // ==================== 类型转换工具 ====================

    private static Long asLong(Object o) {
        if (o == null) {
            return null;
        }
        if (o instanceof Number n) {
            return n.longValue();
        }
        return Long.valueOf(o.toString());
    }

    private static String asString(Object o) {
        return o == null ? null : o.toString();
    }

    private static Boolean asBoolean(Object o) {
        if (o == null) {
            return null;
        }
        if (o instanceof Boolean b) {
            return b;
        }
        return Boolean.valueOf(o.toString());
    }

    private static BigDecimal asDecimal(Object o) {
        if (o == null) {
            return null;
        }
        if (o instanceof BigDecimal bd) {
            return bd;
        }
        return new BigDecimal(o.toString());
    }

    private static LocalDateTime asLocalDateTime(Object o) {
        if (o == null) {
            return null;
        }
        if (o instanceof LocalDateTime ldt) {
            return ldt;
        }
        if (o instanceof Timestamp ts) {
            return ts.toLocalDateTime();
        }
        return null;
    }
}
