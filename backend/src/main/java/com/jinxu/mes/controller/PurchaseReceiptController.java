package com.jinxu.mes.controller;

import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.common.result.R;
import com.jinxu.mes.dto.PurchaseReceiptSaveDTO;
import com.jinxu.mes.service.PurchaseReceiptService;
import com.jinxu.mes.vo.PurchaseReceiptVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 采购入库 Controller（主子单 CRUD）
 */
@Tag(name = "采购入库", description = "采购入库单的列表、详情、新增/编辑、删除")
@RestController
@RequestMapping("/purchase-receipt")
@RequiredArgsConstructor
public class PurchaseReceiptController {

    private final PurchaseReceiptService purchaseReceiptService;

    @Operation(summary = "分页查询")
    @GetMapping("/page")
    public R<PageResult<PurchaseReceiptVO>> page(@RequestParam(defaultValue = "1") long page,
                                                 @RequestParam(defaultValue = "20") long pageSize,
                                                 @RequestParam(required = false) String keyword,
                                                 @RequestParam(required = false) Integer status) {
        return R.ok(purchaseReceiptService.page(page, pageSize, keyword, status));
    }

    @Operation(summary = "详情（含明细）")
    @GetMapping("/{id}")
    public R<PurchaseReceiptVO> get(@PathVariable Long id) {
        return R.ok(purchaseReceiptService.getById(id));
    }

    @Operation(summary = "新增/编辑")
    @PostMapping
    public R<PurchaseReceiptVO> save(@Valid @RequestBody PurchaseReceiptSaveDTO dto) {
        return R.ok(purchaseReceiptService.save(dto));
    }

    @Operation(summary = "删除")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        purchaseReceiptService.delete(id);
        return R.ok();
    }
}
