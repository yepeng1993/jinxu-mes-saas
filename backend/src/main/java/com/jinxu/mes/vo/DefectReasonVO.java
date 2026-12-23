package com.jinxu.mes.vo;

import lombok.Data;

/**
 * 不良原因字典响应 VO
 */
@Data
public class DefectReasonVO {

    private Long id;
    private String code;
    private String name;
    private String category;
}
