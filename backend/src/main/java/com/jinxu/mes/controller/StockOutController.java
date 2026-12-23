package com.jinxu.mes.controller;

import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.common.result.R;
import com.jinxu.mes.dto.StockOutCreateDTO;
import com.jinxu.mes.service.StockOutService;
import com.jinxu.mes.vo.StockOutVO;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 领料出库 Controller（ISSUE：扣减库存、写流水）
 */
@Tag(name = "领料出库", description = "按工单领料出库，单价取移动加权均价")
@RestController
@RequestMapping("/stock-out")
@RequiredArgsConstructor
public class StockOutController {

    private final StockOutService stockOutService;

    @Operation(summary = "分页查询")
    @GetMapping("/page")
    public R<PageResult<StockOutVO>> page(@RequestParam(defaultValue = "1") long page,
                                          @RequestParam(defaultValue = "20") long pageSize,
                                          @RequestParam(required = false) String keyword,
                                          @RequestParam(required = false) Integer status) {
        return R.ok(stockOutService.page(page, pageSize, keyword, status));
    }

    @Operation(summary = "详情（含明细）")
    @GetMapping("/{id}")
    public R<StockOutVO> get(@PathVariable Long id) {
        return R.ok(stockOutService.getById(id));
    }

    @Operation(summary = "新建领料出库单")
    @PostMapping
    public R<StockOutVO> create(@Valid @RequestBody StockOutCreateDTO dto) {
        return R.ok(stockOutService.create(dto));
    }

    @Operation(summary = "作废领料单（反向加回库存）")
    @PostMapping("/{id}/cancel")
    public R<Void> cancel(@PathVariable Long id) {
        stockOutService.cancel(id);
        return R.ok();
    }
}
