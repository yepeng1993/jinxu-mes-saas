package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 客户 */
@Data @EqualsAndHashCode(callSuper = true) @TableName("t_customer")
public class CustomerDO extends BaseDO {
    private String customerCode;
    private String customerName;
    private String contactName;
    private String contactPhone;
    private String contactEmail;
    private String address;
    private String settleMethod;
    private String taxNo;
    private String remark;
}
