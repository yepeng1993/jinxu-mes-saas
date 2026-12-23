package com.jinxu.mes.vo;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 模具档案响应 VO（模具表字段 + 产品名 / 冲次使用百分比）
 */
@Data
public class MoldVO {

    private Long id;
    private Long tenantId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Boolean isDeleted;

    /** 模具编号 */
    private String moldCode;

    /** 模具名称 */
    private String moldName;

    /** 适用产品 */
    private Long productId;

    /** 类型 */
    private String type;

    /** 预警冲次 */
    private Long warningStroke;

    /** 最大冲次 */
    private Long maxStroke;

    /** 累计冲次 */
    private Long currentStroke;

    /** 状态 1正常 2维修中 3停用 4报废 */
    private Integer status;

    /** 存放位置 */
    private String location;

    /** 采购日期 */
    private LocalDate purchaseDate;

    private String remark;

    /** 产品名称（展示） */
    private String productName;

    /** 冲次使用百分比（展示） */
    private Integer strokeUsagePct;
}
