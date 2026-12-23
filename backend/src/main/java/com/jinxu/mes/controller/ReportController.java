package com.jinxu.mes.controller;

import com.jinxu.mes.common.result.R;
import com.jinxu.mes.service.ReportService;
import com.jinxu.mes.vo.ProductionReportVO;
import com.jinxu.mes.vo.StockReportVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 报表接口（报表中心：生产报表 / 库存报表，只读聚合）
 */
@Tag(name = "报表中心", description = "生产报表 / 库存报表")
@RestController
@RequestMapping("/report")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reportService;

    @Operation(summary = "生产报表（按工单聚合，可按期间过滤）")
    @GetMapping("/production")
    public R<List<ProductionReportVO>> production(@RequestParam(required = false) String period) {
        return R.ok(reportService.productionReport(period));
    }

    @Operation(summary = "库存报表（按物料+仓库聚合）")
    @GetMapping("/stock")
    public R<List<StockReportVO>> stock() {
        return R.ok(reportService.stockReport());
    }
}
