package com.jinxu.mes.controller;

import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.common.result.R;
import com.jinxu.mes.service.StockService;
import com.jinxu.mes.vo.StockAvailableVO;
import com.jinxu.mes.vo.StockVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 实时库存 Controller（可用量可信）
 */
@Tag(name = "实时库存", description = "t_stock 实时汇总，板材同时展示吨/张")
@RestController
@RequestMapping("/stock")
@RequiredArgsConstructor
public class StockController {

    private final StockService stockService;

    @Operation(summary = "分页查询实时库存")
    @GetMapping("/page")
    public R<PageResult<StockVO>> page(@RequestParam(defaultValue = "1") long page,
                                       @RequestParam(defaultValue = "20") long pageSize,
                                       @RequestParam(required = false) Long materialId,
                                       @RequestParam(required = false) Long warehouseId,
                                       @RequestParam(required = false) String keyword) {
        return R.ok(stockService.page(page, pageSize, materialId, warehouseId, keyword));
    }

    @Operation(summary = "单物料可用量（跨批次汇总，查不到返回 0）")
    @GetMapping("/available")
    public R<StockAvailableVO> available(@RequestParam Long materialId,
                                         @RequestParam(required = false) Long warehouseId) {
        return R.ok(stockService.available(materialId, warehouseId));
    }
}
