package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 供应商 */
@Data @EqualsAndHashCode(callSuper = true) @TableName("t_supplier")
public class SupplierDO extends BaseDO {
    private String supplierCode;
    private String supplierName;
    private String contactName;
    private String contactPhone;
    private String contactEmail;
    private String address;
    private String supplyType; // RAW_MATERIAL / OUTSOURCING / MOLD
    private String remark;
}
