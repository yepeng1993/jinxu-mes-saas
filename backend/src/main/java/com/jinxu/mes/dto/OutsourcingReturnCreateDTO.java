package com.jinxu.mes.dto;

import lombok.Data;

import java.time.LocalDate;
import java.util.List;

/**
 * 新建外协回料单请求
 */
@Data
public class OutsourcingReturnCreateDTO {

    /** 回料单号（可空，服务端自动生成） */
    private String docNo;

    /** 关联发料单 */
    private Long issueId;

    /** 绑定工单 */
    private Long orderId;

    /** 供应商 */
    private Long supplierId;

    /** 回料日期 */
    private LocalDate returnDate;

    /** 备注 */
    private String remark;

    /** 回料明细 */
    private List<OutsourcingItemDTO> items;
}
