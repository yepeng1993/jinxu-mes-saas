package com.jinxu.mes.controller;

import cn.dev33.satoken.annotation.SaCheckRole;
import cn.dev33.satoken.annotation.SaMode;
import com.jinxu.mes.common.result.R;
import com.jinxu.mes.common.util.DateUtils;
import com.jinxu.mes.common.util.ExcelUtils;
import com.jinxu.mes.feature.FeatureEnabled;
import com.jinxu.mes.service.OrderCostService;
import com.jinxu.mes.vo.OrderCostBreakdownVO;
import com.jinxu.mes.vo.OrderCostExcelVO;
import com.jinxu.mes.vo.OrderCostVO;
import com.jinxu.mes.vo.RecalcAllVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;

/**
 * ★ 成本管理 Controller（独立模块）
 * 毛利报表 + 成本重算
 */
@FeatureEnabled(featureCode = "COST_MANAGEMENT", moduleName = "成本管理")
@Tag(name = "成本管理", description = "工单毛利核算、报表导出")
@SaCheckRole(value = {"ADMIN", "BOSS", "INTERNAL"}, mode = SaMode.OR)
@RestController
@RequestMapping("/order-cost")
@RequiredArgsConstructor
public class OrderCostController {

    private final OrderCostService orderCostService;

    @Operation(summary = "重算指定工单成本")
    @PostMapping("/calc/{orderId}")
    public R<OrderCostVO> calc(@PathVariable Long orderId) {
        return R.ok(orderCostService.calcAndSave(orderId));
    }

    @Operation(summary = "批量重算全部工单成本")
    @PostMapping("/recalc-all")
    public R<RecalcAllVO> recalcAll() {
        int n = orderCostService.recalcAll();
        RecalcAllVO vo = new RecalcAllVO();
        vo.setRecalced(n);
        return R.ok(vo);
    }

    @Operation(summary = "毛利报表查询（按工单）")
    @GetMapping("/gross-profit")
    public R<List<OrderCostVO>> grossProfit(
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            @RequestParam(required = false) String keyword) {
        return R.ok(orderCostService.grossProfitReport(productId, status, startDate, endDate, keyword));
    }

    @Operation(summary = "毛利报表导出 Excel")
    @GetMapping("/gross-profit/export")
    public void exportGrossProfit(
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            @RequestParam(required = false) String keyword,
            HttpServletResponse response) throws IOException {
        // 数据来源与页面报表同一条查询（含 tenant_id 隔离），R3：导出 == 报表
        List<OrderCostExcelVO> data =
                orderCostService.exportGrossProfit(productId, status, startDate, endDate, keyword);

        // 统一导出：响应头、文件名时间戳、UTF-8 编码由 ExcelUtils 收敛，避免各接口各写一套
        ExcelUtils.write(response, "工单毛利报表_" + DateUtils.timestampForFile(),
                "工单毛利报表", OrderCostExcelVO.class, data);
    }

    @Operation(summary = "工单毛利下钻（材料/外协/人工/制造费用明细）")
    @GetMapping("/{orderId}/breakdown")
    public R<OrderCostBreakdownVO> breakdown(@PathVariable Long orderId) {
        return R.ok(orderCostService.breakdown(orderId));
    }

    @Operation(summary = "工单详情成本明细")
    @GetMapping("/{orderId}")
    public R<OrderCostVO> detail(@PathVariable Long orderId) {
        return R.ok(orderCostService.calcAndSave(orderId));
    }
}
