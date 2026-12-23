package com.jinxu.mes.controller;

import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.common.result.R;
import com.jinxu.mes.dto.MoldUsageSaveDTO;
import com.jinxu.mes.service.MoldUsageService;
import com.jinxu.mes.vo.MoldUsageVO;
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
 * 模具领用/归还接口（管理端 CRUD，均只操作当前租户数据）
 */
@Tag(name = "模具领用", description = "模具领用/归还管理端 CRUD")
@RestController
@RequestMapping("/mold-usage")
@RequiredArgsConstructor
public class MoldUsageController {

    private final MoldUsageService moldUsageService;

    @Operation(summary = "领用记录分页查询")
    @GetMapping("/page")
    public R<PageResult<MoldUsageVO>> page(@RequestParam(defaultValue = "1") long page,
                                           @RequestParam(defaultValue = "20") long pageSize,
                                           @RequestParam(required = false) Long moldId) {
        return R.ok(moldUsageService.page(page, pageSize, moldId));
    }

    @Operation(summary = "领用记录详情")
    @GetMapping("/{id}")
    public R<MoldUsageVO> get(@PathVariable Long id) {
        return R.ok(moldUsageService.getById(id));
    }

    @Operation(summary = "领用记录新增或更新")
    @PostMapping
    public R<MoldUsageVO> save(@Valid @RequestBody MoldUsageSaveDTO dto) {
        return R.ok(moldUsageService.save(dto));
    }

    @Operation(summary = "领用记录删除")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        moldUsageService.delete(id);
        return R.ok();
    }
}
