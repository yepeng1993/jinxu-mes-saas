package com.jinxu.mes.vo;

import lombok.Data;

import java.util.List;

/**
 * 当前用户信息 VO（含租户与菜单树）
 */
@Data
public class ProfileVO {

    /** 用户信息 */
    private UserInfo user;

    /** 租户信息 */
    private TenantInfo tenant;

    /** 菜单树 */
    private List<MenuVO> menus;

    /** 用户信息 */
    @Data
    public static class UserInfo {
        private Long id;
        private String username;
        private String realName;
        private String phone;
        private String roleType;
    }

    /** 租户信息 */
    @Data
    public static class TenantInfo {
        private Long id;
        private String code;
        private String name;
        private String industryPackage;
        private Boolean saasMode;
    }
}
