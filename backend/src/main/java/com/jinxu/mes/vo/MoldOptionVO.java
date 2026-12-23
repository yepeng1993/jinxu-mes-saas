package com.jinxu.mes.vo;

import lombok.Data;

/**
 * 模具下拉选项 VO（轻量）
 * <p>供模具领用 / 修模下拉选择使用。</p>
 */
@Data
public class MoldOptionVO {

    /** 模具ID */
    private Long id;

    /** 模具编号 */
    private String moldCode;

    /** 模具名称 */
    private String moldName;
}
