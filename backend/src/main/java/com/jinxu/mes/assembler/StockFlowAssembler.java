package com.jinxu.mes.assembler;

import com.jinxu.mes.vo.ReconcileVO;
import com.jinxu.mes.vo.StockFlowVO;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** 库存流水转换器（JdbcTemplate 查询行 → VO） */
@Component
public class StockFlowAssembler {

    /** 分页行 Map → VO */
    public StockFlowVO toVO(Map<String, Object> row) {
        if (row == null) {
            return null;
        }
        StockFlowVO v = new StockFlowVO();
        v.setId(asLong(row.get("id")));
        v.setCreatedAt(asLocalDateTime(row.get("createdAt")));
        v.setWarehouseId(asLong(row.get("warehouseId")));
        v.setLocationId(asLong(row.get("locationId")));
        v.setMaterialId(asLong(row.get("materialId")));
        v.setBatchNo(asString(row.get("batchNo")));
        v.setBizType(asString(row.get("bizType")));
        v.setBizId(asLong(row.get("bizId")));
        v.setBizNo(asString(row.get("bizNo")));
        v.setQuantity(asDecimal(row.get("quantity")));
        v.setQuantityTon(asDecimal(row.get("quantityTon")));
        v.setQuantitySheet(asDecimal(row.get("quantitySheet")));
        v.setBeforeQty(asDecimal(row.get("beforeQty")));
        v.setAfterQty(asDecimal(row.get("afterQty")));
        v.setUnitCost(asDecimal(row.get("unitCost")));
        v.setOperatorId(asLong(row.get("operatorId")));
        v.setRemark(asString(row.get("remark")));
        return v;
    }

    public List<StockFlowVO> toVOList(List<Map<String, Object>> rows) {
        if (rows == null) {
            return null;
        }
        List<StockFlowVO> r = new ArrayList<>(rows.size());
        for (Map<String, Object> row : rows) {
            r.add(toVO(row));
        }
        return r;
    }

    /** 对平校验结果 → VO */
    public ReconcileVO toReconcileVO(Long materialId, Long warehouseId,
                                     BigDecimal stockQty, BigDecimal flowSum, BigDecimal diff) {
        ReconcileVO v = new ReconcileVO();
        v.setMaterialId(materialId);
        v.setWarehouseId(warehouseId);
        v.setStockQty(stockQty);
        v.setFlowSum(flowSum);
        v.setDiff(diff);
        v.setBalanced(diff.compareTo(BigDecimal.ZERO) == 0);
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
