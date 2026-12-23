package com.jinxu.mes.dto;

import lombok.Data;

import java.time.LocalDate;
import java.util.List;

/**
 * 新建外协发料单请求
 */
@Data
public class OutsourcingIssueCreateDTO {

    /** 发料单号（可空，服务端自动生成） */
    private String docNo;

    /** 绑定工单 */
    private Long orderId;

    /** 供应商 */
    private Long supplierId;

    /** 发料日期 */
    private LocalDate issueDate;

    /** 备注 */
    private String remark;

    /** 发料明细 */
    private List<OutsourcingItemDTO> items;
}
