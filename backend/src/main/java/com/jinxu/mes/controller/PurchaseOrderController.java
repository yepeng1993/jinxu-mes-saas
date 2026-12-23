package com.jinxu.mes.controller;

import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.common.result.R;
import com.jinxu.mes.dto.PurchaseOrderSaveDTO;
import com.jinxu.mes.service.PurchaseOrderService;
import com.jinxu.mes.vo.OrderOptionVO;
import com.jinxu.mes.vo.PurchaseOrderVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 采购订单 Controller（主子单 CRUD）
 */
@Tag(name = "采购订单", description = "采购订单的列表、详情、新增/编辑、删除")
@RestController
@RequestMapping("/purchase-order")
@RequiredArgsConstructor
public class PurchaseOrderController {

    private final PurchaseOrderService purchaseOrderService;

    @Operation(summary = "分页查询")
    @GetMapping("/page")
    public R<PageResult<PurchaseOrderVO>> page(@RequestParam(defaultValue = "1") long page,
                                               @RequestParam(defaultValue = "20") long pageSize,
                                               @RequestParam(required = false) String keyword,
                                               @RequestParam(required = false) Integer status) {
        return R.ok(purchaseOrderService.page(page, pageSize, keyword, status));
    }

    @Operation(summary = "下拉选项")
    @GetMapping("/options")
    public R<List<OrderOptionVO>> options() {
        return R.ok(purchaseOrderService.options());
    }

    @Operation(summary = "详情（含明细）")
    @GetMapping("/{id}")
    public R<PurchaseOrderVO> get(@PathVariable Long id) {
        return R.ok(purchaseOrderService.getById(id));
    }

    @Operation(summary = "新增/编辑")
    @PostMapping
    public R<PurchaseOrderVO> save(@Valid @RequestBody PurchaseOrderSaveDTO dto) {
        return R.ok(purchaseOrderService.save(dto));
    }

    @Operation(summary = "删除")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        purchaseOrderService.delete(id);
        return R.ok();
    }
}
