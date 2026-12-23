package com.jinxu.mes.controller;

import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.common.result.R;
import com.jinxu.mes.dto.OrderReportCreateDTO;
import com.jinxu.mes.service.OrderReportService;
import com.jinxu.mes.vo.OrderReportVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * ★ 报工 Controller
 */
@Tag(name = "报工", description = "工单报工：合格数/不良数累加")
@RestController
@RequestMapping("/order-report")
@RequiredArgsConstructor
public class OrderReportController {

    private final OrderReportService reportService;

    @Operation(summary = "分页查询报工记录")
    @GetMapping("/page")
    public R<PageResult<OrderReportVO>> page(@RequestParam(defaultValue = "1") long page,
                                           @RequestParam(defaultValue = "20") long pageSize,
                                           @RequestParam(required = false) Long orderId) {
        return R.ok(reportService.page(page, pageSize, orderId));
    }

    @Operation(summary = "某工单的全部报工记录")
    @GetMapping("/by-order/{orderId}")
    public R<List<OrderReportVO>> byOrder(@PathVariable Long orderId) {
        return R.ok(reportService.byOrder(orderId));
    }

    @Operation(summary = "新增报工")
    @PostMapping
    public R<OrderReportVO> create(@RequestBody OrderReportCreateDTO body) {
        return R.ok(reportService.create(body));
    }
}
