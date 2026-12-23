package com.jinxu.mes.dto;

import com.jinxu.mes.common.exception.ErrorMsg;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

/**
 * 供应商新增/更新请求 DTO
 * 字段名与前端原请求体 key 一致
 */
@Data
public class SupplierSaveDTO {

    /** 主键（为空=新增） */
    private Long id;

    /** 供应商编码 */
    @NotBlank(message = ErrorMsg.BASIC_CODE_REQUIRED)
    private String supplierCode;

    /** 供应商名称 */
    @NotBlank(message = ErrorMsg.BASIC_NAME_REQUIRED)
    private String supplierName;

    /** 联系人 */
    private String contactName;

    /** 联系电话（可选；填写时须为手机号或带区号座机） */
    @Pattern(regexp = "^$|^1[3-9]\\d{9}$|^0\\d{2,3}-?\\d{3,4}-?\\d{4}$",
            message = ErrorMsg.BASIC_PHONE_INVALID)
    private String contactPhone;

    /** 联系邮箱（可选；填写时须为合法邮箱） */
    @Email(message = ErrorMsg.BASIC_EMAIL_INVALID)
    private String contactEmail;

    /** 地址 */
    private String address;

    /** 供应类型 RAW_MATERIAL/OUTSOURCING/MOLD */
    private String supplyType;

    /** 备注 */
    private String remark;
}
