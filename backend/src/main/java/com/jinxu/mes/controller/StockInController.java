package com.jinxu.mes.controller;

import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.common.result.R;
import com.jinxu.mes.dto.StockInCreateDTO;
import com.jinxu.mes.service.StockInService;
import com.jinxu.mes.vo.StockInVO;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 入库单 Controller（板材按吨/按张入库，自动换算并汇总库存）
 */
@Tag(name = "入库单", description = "采购/成品入库，板材吨↔张自动换算")
@RestController
@RequestMapping("/stock-in")
@RequiredArgsConstructor
public class StockInController {

    private final StockInService stockInService;

    @Operation(summary = "分页查询")
    @GetMapping("/page")
    public R<PageResult<StockInVO>> page(@RequestParam(defaultValue = "1") long page,
                                         @RequestParam(defaultValue = "20") long pageSize,
                                         @RequestParam(required = false) String docType,
                                         @RequestParam(required = false) String keyword) {
        return R.ok(stockInService.page(page, pageSize, docType, keyword));
    }

    @Operation(summary = "详情（含明细）")
    @GetMapping("/{id}")
    public R<StockInVO> get(@PathVariable Long id) {
        return R.ok(stockInService.getById(id));
    }

    @Operation(summary = "新建入库单")
    @PostMapping
    public R<StockInVO> create(@Valid @RequestBody StockInCreateDTO dto) {
        return R.ok(stockInService.create(dto));
    }

    @Operation(summary = "作废入库单（反向扣减库存）")
    @PostMapping("/{id}/cancel")
    public R<Void> cancel(@PathVariable Long id) {
        stockInService.cancel(id);
        return R.ok();
    }
}
