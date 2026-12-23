package com.jinxu.mes.dto;

import com.jinxu.mes.common.exception.ErrorMsg;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 仓库新增/更新请求 DTO
 * 字段名与前端原请求体 key 一致
 */
@Data
public class WarehouseSaveDTO {

    /** 主键（为空=新增） */
    private Long id;

    /** 仓库编码 */
    @NotBlank(message = ErrorMsg.BASIC_CODE_REQUIRED)
    private String warehouseCode;

    /** 仓库名称 */
    @NotBlank(message = ErrorMsg.BASIC_NAME_REQUIRED)
    private String warehouseName;

    /** 仓库类型 RAW/FG/WASTE/OUTSOURCE */
    private String warehouseType;

    /** 地址 */
    private String address;

    /** 负责人ID */
    private Long managerId;
}
