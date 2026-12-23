package com.jinxu.mes.controller;

import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.common.result.R;
import com.jinxu.mes.dto.MaterialSaveDTO;
import com.jinxu.mes.service.MaterialService;
import com.jinxu.mes.vo.MaterialOptionVO;
import com.jinxu.mes.vo.MaterialVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

/**
 * 物料档案 Controller（含板材）
 */
@Tag(name = "物料档案", description = "含板材自动换算（单张重量/吨↔张）")
@RestController
@RequestMapping("/material")
@RequiredArgsConstructor
public class MaterialController {

    private final MaterialService materialService;

    @Operation(summary = "分页查询")
    @GetMapping("/page")
    public R<PageResult<MaterialVO>> page(@RequestParam(defaultValue = "1") long page,
                                         @RequestParam(defaultValue = "20") long pageSize,
                                         @RequestParam(required = false) String keyword,
                                         @RequestParam(required = false) Boolean isPlate) {
        return R.ok(materialService.page(page, pageSize, keyword, isPlate));
    }

    @Operation(summary = "下拉选项（轻量：id/编码/名称/吨张系数）")
    @GetMapping("/options")
    public R<List<MaterialOptionVO>> options(@RequestParam(required = false) Boolean isPlate) {
        return R.ok(materialService.options(isPlate));
    }

    @Operation(summary = "详情")
    @GetMapping("/{id}")
    public R<MaterialVO> get(@PathVariable Long id) {
        return R.ok(materialService.getById(id));
    }

    @Operation(summary = "新增或更新（板材自动计算单重）")
    @PostMapping
    public R<MaterialVO> save(@Valid @RequestBody MaterialSaveDTO material) {
        return R.ok(materialService.save(material));
    }

    @Operation(summary = "删除")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        materialService.delete(id);
        return R.ok();
    }

    @Operation(summary = "板材吨→张换算")
    @GetMapping("/convert/ton-to-sheet")
    public R<BigDecimal> tonToSheet(@RequestParam Long materialId,
                                     @RequestParam BigDecimal tons) {
        return R.ok(materialService.tonToSheet(materialId, tons));
    }

    @Operation(summary = "板材张→吨换算")
    @GetMapping("/convert/sheet-to-ton")
    public R<BigDecimal> sheetToTon(@RequestParam Long materialId,
                                      @RequestParam BigDecimal sheets) {
        return R.ok(materialService.sheetToTon(materialId, sheets));
    }
}
