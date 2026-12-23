package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 实时库存（汇总表） */
@Data @EqualsAndHashCode(callSuper = false) @TableName("t_stock")
public class StockDO {
    private Long id;
    private Long tenantId;
    private Long warehouseId;
    private Long materialId;
    private String batchNo;
    private java.math.BigDecimal quantity;
}
