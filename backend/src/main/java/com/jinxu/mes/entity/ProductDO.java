package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 产品档案 */
@Data @EqualsAndHashCode(callSuper = true) @TableName("t_product")
public class ProductDO extends BaseDO {
    private String productCode;
    private String productName;
    private String spec;
    private String category;
    private String unit;
    private String imageUrl;
    private String remark;
}
