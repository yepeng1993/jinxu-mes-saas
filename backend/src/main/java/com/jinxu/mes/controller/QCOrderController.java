package com.jinxu.mes.controller;

import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.common.result.R;
import com.jinxu.mes.dto.QCOrderSaveDTO;
import com.jinxu.mes.service.QCOrderService;
import com.jinxu.mes.vo.QCOrderVO;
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
 * 质检单接口（管理端 CRUD，均只操作当前租户数据）
 */
@Tag(name = "质检单", description = "质检单管理端 CRUD")
@RestController
@RequestMapping("/qc-order")
@RequiredArgsConstructor
public class QCOrderController {

    private final QCOrderService qcOrderService;

    @Operation(summary = "质检单分页查询")
    @GetMapping("/page")
    public R<PageResult<QCOrderVO>> page(@RequestParam(defaultValue = "1") long page,
                                         @RequestParam(defaultValue = "20") long pageSize,
                                         @RequestParam(required = false) String keyword) {
        return R.ok(qcOrderService.page(page, pageSize, keyword));
    }

    @Operation(summary = "质检单详情")
    @GetMapping("/{id}")
    public R<QCOrderVO> get(@PathVariable Long id) {
        return R.ok(qcOrderService.getById(id));
    }

    @Operation(summary = "质检单新增或更新")
    @PostMapping
    public R<QCOrderVO> save(@Valid @RequestBody QCOrderSaveDTO dto) {
        return R.ok(qcOrderService.save(dto));
    }

    @Operation(summary = "质检单删除")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        qcOrderService.delete(id);
        return R.ok();
    }
}
