package com.jinxu.mes.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 外协回料单 VO
 */
@Data
public class OutsourcingReturnVO {

    private Long id;
    private Long tenantId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Boolean isDeleted;

    /** 回料单号 */
    private String docNo;

    /** 关联发料单 */
    private Long issueId;

    /** 绑定工单 */
    private Long orderId;

    /** 供应商 */
    private Long supplierId;

    /** 回料日期 */
    private LocalDate returnDate;

    /** 总回料数量 */
    private BigDecimal totalQty;

    private String remark;

    private Integer status;

    /** 关联发料单号（展示字段） */
    private String issueNo;

    /** 关联工单号（展示字段） */
    private String orderNo;

    /** 供应商名称（展示字段） */
    private String supplierName;

    /** 损耗 = 该发料单发料数量 − 该工单已回料数量（展示字段） */
    private BigDecimal lossQty;

    /** 回料明细 */
    private List<OutsourcingReturnItemVO> items;
}
