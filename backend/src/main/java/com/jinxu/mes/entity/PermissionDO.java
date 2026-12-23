package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;

/**
 * 权限（t_permission，全局字典表，无 tenant_id）
 */
@Data
@TableName("t_permission")
public class PermissionDO implements Serializable {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String permCode;
    private String permName;
    private String module;
}
