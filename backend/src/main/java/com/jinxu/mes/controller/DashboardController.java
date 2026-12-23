package com.jinxu.mes.controller;

import com.jinxu.mes.common.result.R;
import com.jinxu.mes.service.DashboardService;
import com.jinxu.mes.vo.DashboardBoardVO;
import com.jinxu.mes.vo.DashboardSummaryVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 首页概览接口
 */
@Tag(name = "首页概览", description = "驾驶舱统计概览")
@RestController
@RequestMapping("/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;

    @Operation(summary = "概览统计")
    @GetMapping("/summary")
    public R<DashboardSummaryVO> summary() {
        return R.ok(dashboardService.summary());
    }

    @Operation(summary = "看板聚合数据（生产执行/库存/质量）")
    @GetMapping("/board")
    public R<DashboardBoardVO> board() {
        return R.ok(dashboardService.board());
    }
}
