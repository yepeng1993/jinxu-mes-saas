package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;

/** 入库单（纯表映射 t_stock_in） */
@Data @EqualsAndHashCode(callSuper = true) @TableName("t_stock_in")
public class StockInDO extends BaseDO {
    private String docNo;
    private String docType; // PURCHASE/FINISHED/RETURN/OUTSOURCE/REMNANT
    private String refOrderNo;
    private Long warehouseId;
    /** 入库日期 */
    private LocalDate inDate;
    /** 备注 */
    private String remark;
    private Integer status;
    /** 制单人 */
    private Long createdBy;
}
