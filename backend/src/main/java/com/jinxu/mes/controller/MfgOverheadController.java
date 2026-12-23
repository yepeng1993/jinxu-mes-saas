package com.jinxu.mes.controller;

import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.common.result.R;
import com.jinxu.mes.dto.MfgOverheadSaveDTO;
import com.jinxu.mes.service.MfgOverheadService;
import com.jinxu.mes.vo.MfgOverheadVO;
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
 * 制造费用接口（管理端 CRUD，均只操作当前租户数据）
 */
@Tag(name = "制造费用", description = "制造费用管理端 CRUD")
@RestController
@RequestMapping("/mfg-overhead")
@RequiredArgsConstructor
public class MfgOverheadController {

    private final MfgOverheadService mfgOverheadService;

    @Operation(summary = "制造费用分页查询")
    @GetMapping("/page")
    public R<PageResult<MfgOverheadVO>> page(@RequestParam(defaultValue = "1") long page,
                                             @RequestParam(defaultValue = "20") long pageSize,
                                             @RequestParam(required = false) String keyword) {
        return R.ok(mfgOverheadService.page(page, pageSize, keyword));
    }

    @Operation(summary = "制造费用详情")
    @GetMapping("/{id}")
    public R<MfgOverheadVO> get(@PathVariable Long id) {
        return R.ok(mfgOverheadService.getById(id));
    }

    @Operation(summary = "制造费用新增或更新")
    @PostMapping
    public R<MfgOverheadVO> save(@Valid @RequestBody MfgOverheadSaveDTO dto) {
        return R.ok(mfgOverheadService.save(dto));
    }

    @Operation(summary = "制造费用删除")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        mfgOverheadService.delete(id);
        return R.ok();
    }
}
