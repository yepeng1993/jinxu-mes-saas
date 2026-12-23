package com.jinxu.mes.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 外协发料单 VO
 */
@Data
public class OutsourcingIssueVO {

    private Long id;
    private Long tenantId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Boolean isDeleted;

    /** 发料单号 */
    private String docNo;

    /** 绑定工单 */
    private Long orderId;

    /** 供应商（外协厂） */
    private Long supplierId;

    /** 发料日期 */
    private LocalDate issueDate;

    /** 总数量 */
    private BigDecimal totalQty;

    private String remark;

    /** 状态 1草稿 2已发料 */
    private Integer status;

    /** 关联工单号（展示字段） */
    private String orderNo;

    /** 供应商名称（展示字段） */
    private String supplierName;

    /** 发料明细 */
    private List<OutsourcingIssueItemVO> items;
}
