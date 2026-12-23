package com.jinxu.mes.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 不良原因字典新增 / 更新请求 DTO
 */
@Data
public class DefectReasonSaveDTO {

    /** 主键：为空表示新增，非空表示更新 */
    private Long id;

    /** 原因编码 */
    @NotBlank(message = "不良原因编码不能为空")
    private String code;

    /** 原因名称 */
    @NotBlank(message = "不良原因名称不能为空")
    private String name;

    /** 原因分类 */
    private String category;
}
