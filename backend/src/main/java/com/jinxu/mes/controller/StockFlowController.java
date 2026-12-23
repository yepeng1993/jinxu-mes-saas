package com.jinxu.mes.controller;

import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.common.result.R;
import com.jinxu.mes.service.StockFlowService;
import com.jinxu.mes.vo.ReconcileVO;
import com.jinxu.mes.vo.StockFlowVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 库存流水 Controller（R4 红线：可加总对平）
 */
@Tag(name = "库存流水", description = "任一库存变动流水，支持对平校验")
@RestController
@RequestMapping("/stock-flow")
@RequiredArgsConstructor
public class StockFlowController {

    private final StockFlowService stockFlowService;

    @Operation(summary = "分页查询流水")
    @GetMapping("/page")
    public R<PageResult<StockFlowVO>> page(@RequestParam(defaultValue = "1") long page,
                                           @RequestParam(defaultValue = "20") long pageSize,
                                           @RequestParam(required = false) Long materialId,
                                           @RequestParam(required = false) Long warehouseId) {
        return R.ok(stockFlowService.page(page, pageSize, materialId, warehouseId));
    }

    @Operation(summary = "对平校验（stockQty vs flowSum）")
    @GetMapping("/reconcile")
    public R<ReconcileVO> reconcile(@RequestParam(required = false) Long materialId,
                                    @RequestParam(required = false) Long warehouseId) {
        return R.ok(stockFlowService.reconcile(materialId, warehouseId));
    }
}
