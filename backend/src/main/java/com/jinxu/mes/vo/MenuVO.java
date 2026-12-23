package com.jinxu.mes.vo;

import lombok.Data;
import java.util.List;

/** 菜单 VO（动态渲染用） */
@Data
public class MenuVO {
    private Long id;
    private String menuCode;
    private String menuName;
    private String routePath;
    private String componentPath;
    private String icon;
    private Integer sortOrder;
    private String featureCode;
    private List<MenuVO> children;
}
