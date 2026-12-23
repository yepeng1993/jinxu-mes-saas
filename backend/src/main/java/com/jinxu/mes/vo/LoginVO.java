package com.jinxu.mes.vo;

import lombok.Data;
import java.util.List;

/** 登录返回 VO */
@Data
public class LoginVO {
    private String token;
    private Long userId;
    private String username;
    private String realName;
    private String roleType;
    private Long tenantId;
    private String tenantCode;
    private String tenantName;
    private String industryPackage;
    private Boolean saasMode;
}
