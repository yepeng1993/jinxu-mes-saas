package com.jinxu.mes.controller;

import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.common.result.R;
import com.jinxu.mes.dto.BomSaveDTO;
import com.jinxu.mes.service.BomService;
import com.jinxu.mes.vo.BomVO;
import com.jinxu.mes.vo.ProductBomVO;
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

import java.util.List;

/**
 * BOM（物料清单）管理接口
 */
@Tag(name = "BOM", description = "物料清单管理")
@RestController
@RequestMapping("/bom")
@RequiredArgsConstructor
public class BomController {

    private final BomService bomService;

    @Operation(summary = "BOM分页查询")
    @GetMapping("/page")
    public R<PageResult<BomVO>> page(@RequestParam(defaultValue = "1") long page,
                                     @RequestParam(defaultValue = "20") long pageSize,
                                     @RequestParam(required = false) String keyword) {
        return R.ok(bomService.page(page, pageSize, keyword));
    }

    @Operation(summary = "按产品查询 BOM 用料（含物料名称/规格/单位）")
    @GetMapping("/by-product/{productId}")
    public R<List<ProductBomVO>> byProduct(@PathVariable Long productId) {
        return R.ok(bomService.listBomDetailsByProduct(productId));
    }

    @Operation(summary = "BOM详情")
    @GetMapping("/{id}")
    public R<BomVO> get(@PathVariable Long id) {
        return R.ok(bomService.getById(id));
    }

    @Operation(summary = "BOM新增或更新")
    @PostMapping
    public R<BomVO> save(@Valid @RequestBody BomSaveDTO dto) {
        return R.ok(bomService.save(dto));
    }

    @Operation(summary = "BOM删除")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        bomService.delete(id);
        return R.ok();
    }
}
