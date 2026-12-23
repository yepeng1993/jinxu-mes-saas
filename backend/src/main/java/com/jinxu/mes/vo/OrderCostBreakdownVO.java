package com.jinxu.mes.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 工单毛利下钻 VO
 * 顶部汇总 + 四个成本维度逐条明细
 */
@Data
public class OrderCostBreakdownVO {

    /** 工单ID */
    private Long orderId;

    /** 工单号 */
    private String orderNo;

    /** 产品名称（快照） */
    private String productName;

    /** 直接材料成本 */
    private BigDecimal materialCost;

    /** 直接外协加工费 */
    private BigDecimal outsourceCost;

    /** 直接人工 */
    private BigDecimal laborCost;

    /** 分摊制造费用 */
    private BigDecimal mfgOverhead;

    /** 总成本 */
    private BigDecimal totalCost;

    /** 收入 */
    private BigDecimal revenue;

    /** 毛利 */
    private BigDecimal grossProfit;

    /** 毛利率 */
    private BigDecimal grossProfitRate;

    /** 直接材料明细（领料 + 余料回冲） */
    private List<Map<String, Object>> materialList;

    /** 外协分摊明细 */
    private List<Map<String, Object>> outsourceList;

    /** 报工明细（直接人工） */
    private List<Map<String, Object>> laborList;

    /** 制造费用分摊明细 */
    private List<Map<String, Object>> overheadList;
}
