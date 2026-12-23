package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 菜单（动态菜单数据源） */
@Data @EqualsAndHashCode(callSuper = false) @TableName("t_menu")
public class MenuDO {
    private Long id;
    private Long parentId;
    private String menuCode;
    private String menuName;
    private String routePath;
    private String componentPath;
    private String icon;
    private Integer sortOrder;
    private String featureCode;
    private Boolean visible;
}
