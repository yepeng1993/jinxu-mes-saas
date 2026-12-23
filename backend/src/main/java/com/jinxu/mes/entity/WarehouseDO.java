package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 仓库 */
@Data @EqualsAndHashCode(callSuper = true) @TableName("t_warehouse")
public class WarehouseDO extends BaseDO {
    private String warehouseCode;
    private String warehouseName;
    private String warehouseType; // RAW/FG/WASTE/OUTSOURCE
    private String address;
    private Long managerId;
}
