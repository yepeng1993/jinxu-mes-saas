package com.jinxu.mes.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/** 我的计件工资 VO（按月汇总 + 明细，H5 工人端） */
@Data
public class MyWageVO {

    /** 工资期间 yyyy-MM */
    private String period;

    /** 本月计件金额合计 */
    private BigDecimal totalAmount;

    /** 本月计件数量合计 */
    private BigDecimal totalFinishQty;

    /** 本月记录条数 */
    private Integer recordCount;

    /** 计件工资明细列表 */
    private List<MyWageItemVO> items;
}
