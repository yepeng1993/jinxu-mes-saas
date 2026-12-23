package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * ★ 工单成本归集表
 * 自动汇总：材料 + 外协加工费 + 人工 + 制造费用
 * 毛利 = 收入 - 总成本
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("t_order_cost")
public class OrderCostDO {

    private Long id;
    private Long tenantId;
    private Long orderId;

    /** 直接材料成本（按工单实际领料 - 余料回冲） */
    private BigDecimal materialCost;

    /** 直接外协加工费（来自外协费用分摊汇总） */
    private BigDecimal outsourceCost;

    /** 直接人工（报工记录 × 工序单价 汇总） */
    private BigDecimal laborCost;

    /** 分摊制造费用 */
    private BigDecimal mfgOverhead;

    /** 总成本 = material + outsource + labor + mfg */
    private BigDecimal totalCost;

    /** 收入（来自销售订单明细 × 工单完工数量比例折算） */
    private BigDecimal revenue;

    /** 毛利 = revenue - totalCost */
    private BigDecimal grossProfit;

    /** 毛利率 = grossProfit / revenue */
    private BigDecimal grossProfitRate;

    /** 计算时间 */
    private LocalDateTime calcTime;
}
