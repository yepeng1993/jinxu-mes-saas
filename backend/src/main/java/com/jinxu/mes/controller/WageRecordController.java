package com.jinxu.mes.controller;

import cn.dev33.satoken.annotation.SaCheckRole;
import cn.dev33.satoken.annotation.SaMode;
import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.common.result.R;
import com.jinxu.mes.dto.WageRecordSaveDTO;
import com.jinxu.mes.service.WageRecordService;
import com.jinxu.mes.vo.WageRecordVO;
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
 * 计件工资单接口（绩效工资模块）
 */
@Tag(name = "计件工资", description = "计件工资单 CRUD")
@SaCheckRole(value = {"ADMIN", "BOSS", "INTERNAL"}, mode = SaMode.OR)
@RestController
@RequestMapping("/wage-record")
@RequiredArgsConstructor
public class WageRecordController {

    private final WageRecordService wageRecordService;

    @Operation(summary = "分页查询")
    @GetMapping("/page")
    public R<PageResult<WageRecordVO>> page(@RequestParam(defaultValue = "1") long page,
                                            @RequestParam(defaultValue = "20") long pageSize,
                                            @RequestParam(required = false) String keyword,
                                            @RequestParam(required = false) String period) {
        return R.ok(wageRecordService.page(page, pageSize, keyword, period));
    }

    @Operation(summary = "详情")
    @GetMapping("/{id}")
    public R<WageRecordVO> get(@PathVariable Long id) {
        return R.ok(wageRecordService.getById(id));
    }

    @Operation(summary = "新增或更新（金额后端计算）")
    @PostMapping
    public R<WageRecordVO> save(@Valid @RequestBody WageRecordSaveDTO dto) {
        return R.ok(wageRecordService.save(dto));
    }

    @Operation(summary = "删除")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        wageRecordService.delete(id);
        return R.ok();
    }
}
