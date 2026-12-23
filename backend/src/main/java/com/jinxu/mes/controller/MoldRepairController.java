package com.jinxu.mes.controller;

import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.common.result.R;
import com.jinxu.mes.dto.MoldRepairSaveDTO;
import com.jinxu.mes.service.MoldRepairService;
import com.jinxu.mes.vo.MoldRepairVO;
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
 * 修模记录接口（管理端 CRUD，均只操作当前租户数据）
 */
@Tag(name = "修模记录", description = "模具维修记录管理端 CRUD")
@RestController
@RequestMapping("/mold-repair")
@RequiredArgsConstructor
public class MoldRepairController {

    private final MoldRepairService moldRepairService;

    @Operation(summary = "修模记录分页查询")
    @GetMapping("/page")
    public R<PageResult<MoldRepairVO>> page(@RequestParam(defaultValue = "1") long page,
                                            @RequestParam(defaultValue = "20") long pageSize,
                                            @RequestParam(required = false) String keyword) {
        return R.ok(moldRepairService.page(page, pageSize, keyword));
    }

    @Operation(summary = "修模记录详情")
    @GetMapping("/{id}")
    public R<MoldRepairVO> get(@PathVariable Long id) {
        return R.ok(moldRepairService.getById(id));
    }

    @Operation(summary = "修模记录新增或更新")
    @PostMapping
    public R<MoldRepairVO> save(@Valid @RequestBody MoldRepairSaveDTO dto) {
        return R.ok(moldRepairService.save(dto));
    }

    @Operation(summary = "修模记录删除")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        moldRepairService.delete(id);
        return R.ok();
    }
}
