package com.jinxu.mes.controller;

import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.common.result.R;
import com.jinxu.mes.dto.DeliveryNoteSaveDTO;
import com.jinxu.mes.service.DeliveryNoteService;
import com.jinxu.mes.vo.DeliveryNoteVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 送货单 Controller（主子单 CRUD）
 */
@Tag(name = "送货单", description = "送货单的列表、详情、新增/编辑、删除")
@RestController
@RequestMapping("/delivery-note")
@RequiredArgsConstructor
public class DeliveryNoteController {

    private final DeliveryNoteService deliveryNoteService;

    @Operation(summary = "分页查询")
    @GetMapping("/page")
    public R<PageResult<DeliveryNoteVO>> page(@RequestParam(defaultValue = "1") long page,
                                              @RequestParam(defaultValue = "20") long pageSize,
                                              @RequestParam(required = false) String keyword,
                                              @RequestParam(required = false) Integer status) {
        return R.ok(deliveryNoteService.page(page, pageSize, keyword, status));
    }

    @Operation(summary = "详情（含明细）")
    @GetMapping("/{id}")
    public R<DeliveryNoteVO> get(@PathVariable Long id) {
        return R.ok(deliveryNoteService.getById(id));
    }

    @Operation(summary = "新增/编辑")
    @PostMapping
    public R<DeliveryNoteVO> save(@Valid @RequestBody DeliveryNoteSaveDTO dto) {
        return R.ok(deliveryNoteService.save(dto));
    }

    @Operation(summary = "删除")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        deliveryNoteService.delete(id);
        return R.ok();
    }
}
