package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;

/** 出库单（纯表映射 t_stock_out） */
@Data @EqualsAndHashCode(callSuper = true) @TableName("t_stock_out")
public class StockOutDO extends BaseDO {
    private String docNo;
    private String docType; // ISSUE/SALES/OUTSOURCE/SCRAP
    private String refOrderNo;
    private Long warehouseId;
    /** 出库日期 */
    private LocalDate outDate;
    /** 备注 */
    private String remark;
    private Integer status;
    /** 制单人 */
    private Long createdBy;
}
