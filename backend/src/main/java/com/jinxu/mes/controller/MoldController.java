package com.jinxu.mes.controller;

import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.common.result.R;
import com.jinxu.mes.dto.MoldSaveDTO;
import com.jinxu.mes.service.MoldService;
import com.jinxu.mes.vo.MoldOptionVO;
import com.jinxu.mes.vo.MoldVO;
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
 * 模具档案接口（管理端 CRUD + 下拉选项，均只操作当前租户数据）
 */
@Tag(name = "模具档案", description = "模具档案管理端 CRUD 与下拉选项")
@RestController
@RequestMapping("/mold")
@RequiredArgsConstructor
public class MoldController {

    private final MoldService moldService;

    @Operation(summary = "模具分页查询")
    @GetMapping("/page")
    public R<PageResult<MoldVO>> page(@RequestParam(defaultValue = "1") long page,
                                      @RequestParam(defaultValue = "20") long pageSize,
                                      @RequestParam(required = false) String keyword,
                                      @RequestParam(required = false) Integer status) {
        return R.ok(moldService.page(page, pageSize, keyword, status));
    }

    @Operation(summary = "模具下拉选项")
    @GetMapping("/options")
    public R<List<MoldOptionVO>> options() {
        return R.ok(moldService.options());
    }

    @Operation(summary = "模具详情")
    @GetMapping("/{id}")
    public R<MoldVO> get(@PathVariable Long id) {
        return R.ok(moldService.getById(id));
    }

    @Operation(summary = "模具新增或更新")
    @PostMapping
    public R<MoldVO> save(@Valid @RequestBody MoldSaveDTO dto) {
        return R.ok(moldService.save(dto));
    }

    @Operation(summary = "模具删除")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        moldService.delete(id);
        return R.ok();
    }
}
