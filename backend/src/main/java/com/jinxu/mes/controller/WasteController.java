package com.jinxu.mes.controller;

import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.common.result.R;
import com.jinxu.mes.dto.WasteSaveDTO;
import com.jinxu.mes.service.WasteService;
import com.jinxu.mes.vo.WasteVO;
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
 * 废料登记管理接口
 */
@Tag(name = "废料登记", description = "废料登记管理")
@RestController
@RequestMapping("/waste")
@RequiredArgsConstructor
public class WasteController {

    private final WasteService wasteService;

    @Operation(summary = "废料分页查询")
    @GetMapping("/page")
    public R<PageResult<WasteVO>> page(@RequestParam(defaultValue = "1") long page,
                                       @RequestParam(defaultValue = "20") long pageSize,
                                       @RequestParam(required = false) String keyword) {
        return R.ok(wasteService.page(page, pageSize, keyword));
    }

    @Operation(summary = "废料详情")
    @GetMapping("/{id}")
    public R<WasteVO> get(@PathVariable Long id) {
        return R.ok(wasteService.getById(id));
    }

    @Operation(summary = "废料新增或更新")
    @PostMapping
    public R<WasteVO> save(@Valid @RequestBody WasteSaveDTO dto) {
        return R.ok(wasteService.save(dto));
    }

    @Operation(summary = "废料删除")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        wasteService.delete(id);
        return R.ok();
    }
}
