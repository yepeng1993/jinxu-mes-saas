package com.jinxu.mes.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.common.result.R;
import com.jinxu.mes.dto.SalesOrderSaveDTO;
import com.jinxu.mes.service.SalesOrderProductionService;
import com.jinxu.mes.service.SalesOrderService;
import com.jinxu.mes.vo.OrderOptionVO;
import com.jinxu.mes.vo.ProductionOrderCreatedVO;
import com.jinxu.mes.vo.SalesOrderVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 销售订单 Controller（主子单 CRUD + 一键生成生产工单）
 */
@Tag(name = "销售订单", description = "销售订单的列表、详情、新增/编辑、删除、一键生成工单")
@RestController
@RequestMapping("/sales-order")
@RequiredArgsConstructor
public class SalesOrderController {

    private final SalesOrderService salesOrderService;
    private final SalesOrderProductionService salesOrderProductionService;

    @Operation(summary = "分页查询")
    @GetMapping("/page")
    public R<PageResult<SalesOrderVO>> page(@RequestParam(defaultValue = "1") long page,
                                            @RequestParam(defaultValue = "20") long pageSize,
                                            @RequestParam(required = false) String keyword,
                                            @RequestParam(required = false) Integer status) {
        return R.ok(salesOrderService.page(page, pageSize, keyword, status));
    }

    @Operation(summary = "下拉选项")
    @GetMapping("/options")
    public R<List<OrderOptionVO>> options() {
        return R.ok(salesOrderService.options());
    }

    @Operation(summary = "详情（含明细）")
    @GetMapping("/{id}")
    public R<SalesOrderVO> get(@PathVariable Long id) {
        return R.ok(salesOrderService.getById(id));
    }

    @Operation(summary = "新增/编辑")
    @PostMapping
    public R<SalesOrderVO> save(@Valid @RequestBody SalesOrderSaveDTO dto) {
        return R.ok(salesOrderService.save(dto));
    }

    @Operation(summary = "删除")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        salesOrderService.delete(id);
        return R.ok();
    }

    @Operation(summary = "一键生成生产工单（按明细生成工单并展开派工任务）")
    @PostMapping("/{id}/generate-production-order")
    public R<List<ProductionOrderCreatedVO>> generateProductionOrder(@PathVariable Long id) {
        Long operatorId = StpUtil.getLoginIdAsLong();
        return R.ok(salesOrderProductionService.generateProductionOrders(id, operatorId));
    }
}
