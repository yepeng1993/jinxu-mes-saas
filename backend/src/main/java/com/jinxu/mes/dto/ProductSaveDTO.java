package com.jinxu.mes.dto;

import com.jinxu.mes.common.exception.ErrorMsg;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 产品新增/更新请求 DTO
 * 字段名与前端原请求体 key 一致
 */
@Data
public class ProductSaveDTO {

    /** 主键（为空=新增） */
    private Long id;

    /** 产品编码 */
    @NotBlank(message = ErrorMsg.BASIC_CODE_REQUIRED)
    private String productCode;

    /** 产品名称 */
    @NotBlank(message = ErrorMsg.BASIC_NAME_REQUIRED)
    private String productName;

    /** 规格 */
    private String spec;

    /** 分类 */
    private String category;

    /** 单位（字符串） */
    private String unit;

    /** 图片地址 */
    private String imageUrl;

    /** 备注 */
    private String remark;
}
