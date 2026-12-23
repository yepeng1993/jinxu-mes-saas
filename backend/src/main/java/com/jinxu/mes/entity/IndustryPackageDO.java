package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;

/**
 * 行业包（t_industry_package，全局字典表，无 tenant_id）
 */
@Data
@TableName("t_industry_package")
public class IndustryPackageDO implements Serializable {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String packageCode;
    private String packageName;
    private String description;
    private String version;
    private Boolean enabled;
}
