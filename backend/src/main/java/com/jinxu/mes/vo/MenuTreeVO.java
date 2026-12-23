package com.jinxu.mes.vo;

import lombok.Data;

import java.util.List;

/** 菜单树节点 VO（角色授权勾选用） */
@Data
public class MenuTreeVO {
    private Long id;
    private Long parentId;
    private String menuName;
    private List<MenuTreeVO> children;
}
