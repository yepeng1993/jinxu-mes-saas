package com.jinxu.mes.vo;

import lombok.Data;

/**
 * 工单下拉选项 VO（轻量）
 * <p>
 * 仅承载下拉选择所需字段，供前端选择器使用，
 * 替代按分页接口拉全量导致的静默截断（评审项 C-4）。
 */
@Data
public class OrderOptionVO {

    /** 工单ID */
    private Long id;

    /** 工单编号 */
    private String orderNo;

    /** 产品名称快照 */
    private String productNameSnapshot;
}
