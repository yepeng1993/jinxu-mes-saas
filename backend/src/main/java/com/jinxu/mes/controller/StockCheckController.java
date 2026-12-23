package com.jinxu.mes.controller;

import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.common.result.R;
import com.jinxu.mes.dto.StockCheckSaveDTO;
import com.jinxu.mes.service.StockCheckService;
import com.jinxu.mes.vo.StockCheckVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 库存盘点单管理接口
 */
@Tag(name = "库存盘点", description = "库存盘点单管理（主子单）")
@RestController
@RequestMapping("/stock-check")
@RequiredArgsConstructor
public class StockCheckController {

    private final StockCheckService stockCheckService;

    @Operation(summary = "盘点单分页查询")
    @GetMapping("/page")
    public R<PageResult<StockCheckVO>> page(@RequestParam(defaultValue = "1") long page,
                                            @RequestParam(defaultValue = "20") long pageSize,
                                            @RequestParam(required = false) String keyword,
                                            @RequestParam(required = false) Integer status) {
        return R.ok(stockCheckService.page(page, pageSize, keyword, status));
    }

    @Operation(summary = "盘点单详情（含明细）")
    @GetMapping("/{id}")
    public R<StockCheckVO> get(@PathVariable Long id) {
        return R.ok(stockCheckService.getById(id));
    }

    @Operation(summary = "盘点单新增或更新")
    @PostMapping
    public R<StockCheckVO> save(@Valid @RequestBody StockCheckSaveDTO dto) {
        return R.ok(stockCheckService.save(dto));
    }

    @Operation(summary = "盘点单删除")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        stockCheckService.delete(id);
        return R.ok();
    }
}
