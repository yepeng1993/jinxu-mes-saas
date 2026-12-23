package com.jinxu.mes.vo;

import com.alibaba.excel.annotation.ExcelProperty;
import com.alibaba.excel.annotation.write.style.ColumnWidth;
import lombok.Data;

import java.math.BigDecimal;

/**
 * ★ 工单毛利报表导出模型（EasyExcel）
 * <p>列顺序 / 口径与页面「工单毛利报表」完全一致（R3：导出 == 报表）。</p>
 */
@Data
@ColumnWidth(16)
public class OrderCostExcelVO {

    @ExcelProperty("工单号")
    @ColumnWidth(20)
    private String orderNo;

    @ExcelProperty("产品")
    @ColumnWidth(24)
    private String productName;

    @ExcelProperty("收入(元)")
    private BigDecimal revenue;

    @ExcelProperty("材料成本(元)")
    private BigDecimal materialCost;

    @ExcelProperty("外协加工费(元)")
    private BigDecimal outsourceCost;

    @ExcelProperty("直接人工(元)")
    private BigDecimal laborCost;

    @ExcelProperty("制造费用(元)")
    private BigDecimal mfgOverhead;

    @ExcelProperty("总成本(元)")
    private BigDecimal totalCost;

    @ExcelProperty("毛利(元)")
    private BigDecimal grossProfit;

    /** 毛利率，已换算为百分数（如 12.34 表示 12.34%） */
    @ExcelProperty("毛利率(%)")
    private BigDecimal grossProfitRate;
}
