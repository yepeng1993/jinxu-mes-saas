package com.jinxu.mes.controller;

import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.common.result.R;
import com.jinxu.mes.dto.ProductionOrderCompleteDTO;
import com.jinxu.mes.dto.ProductionOrderSaveDTO;
import com.jinxu.mes.service.ProductionOrderService;
import com.jinxu.mes.vo.CompleteResultVO;
import com.jinxu.mes.vo.OrderOptionVO;
import com.jinxu.mes.vo.OrderTaskVO;
import com.jinxu.mes.vo.ProductionOrderVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * ★ 工单 Controller
 * 工单列表 / 新建 / 开工 / 完工（完工自动重算毛利）/ 派工任务
 */
@Tag(name = "工单", description = "工单生命周期：开工/报工/完工+毛利重算")
@RestController
@RequestMapping("/production-order")
@RequiredArgsConstructor
public class ProductionOrderController {

    private final ProductionOrderService orderService;

    @Operation(summary = "分页查询")
    @GetMapping("/page")
    public R<PageResult<ProductionOrderVO>> page(@RequestParam(defaultValue = "1") long page,
                                                @RequestParam(defaultValue = "20") long pageSize,
                                                @RequestParam(required = false) Integer status,
                                                @RequestParam(required = false) String keyword) {
        return R.ok(orderService.page(page, pageSize, status, keyword));
    }

    @Operation(summary = "下拉选项（轻量：id/工单号/产品名）")
    @GetMapping("/options")
    public R<List<OrderOptionVO>> options() {
        return R.ok(orderService.options());
    }

    @Operation(summary = "详情")
    @GetMapping("/{id}")
    public R<ProductionOrderVO> get(@PathVariable Long id) {
        return R.ok(orderService.getById(id));
    }

    @Operation(summary = "新建或更新工单（工单号为空自动生成）")
    @PostMapping
    public R<ProductionOrderVO> save(@RequestBody ProductionOrderSaveDTO order) {
        return R.ok(orderService.save(order));
    }

    @Operation(summary = "开工（待开工→生产中）")
    @PostMapping("/{id}/start")
    public R<ProductionOrderVO> start(@PathVariable Long id) {
        return R.ok(orderService.start(id));
    }

    @Operation(summary = "完工（累加数量并重算工单毛利）")
    @PostMapping("/{id}/complete")
    public R<CompleteResultVO> complete(@PathVariable Long id,
                                        @RequestBody ProductionOrderCompleteDTO body) {
        return R.ok(orderService.complete(id, body));
    }

    @Operation(summary = "工单派工任务列表")
    @GetMapping("/{id}/tasks")
    public R<List<OrderTaskVO>> tasks(@PathVariable Long id) {
        return R.ok(orderService.tasks(id));
    }
}
