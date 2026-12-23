package com.jinxu.mes.vo;

import lombok.Data;

import java.util.List;

/** 行业包 VO（含该包的功能码列表） */
@Data
public class IndustryPackageVO {
    private Long id;
    private String packageCode;
    private String packageName;
    private String description;
    private String version;
    private Boolean enabled;
    /** 该行业包包含的功能码 */
    private List<String> featureCodes;
}
