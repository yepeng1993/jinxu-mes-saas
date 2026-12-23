package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;

/**
 * 行业包功能点（t_package_feature，全局字典表，无 tenant_id）
 */
@Data
@TableName("t_package_feature")
public class PackageFeatureDO implements Serializable {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String packageCode;
    private String featureCode;
    private String featureName;
    private Boolean defaultOn;
    private String description;
    private String menuRoute;
}
