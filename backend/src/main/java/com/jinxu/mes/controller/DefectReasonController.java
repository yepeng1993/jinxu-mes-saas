package com.jinxu.mes.controller;

import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.common.result.R;
import com.jinxu.mes.dto.DefectReasonSaveDTO;
import com.jinxu.mes.service.DefectReasonService;
import com.jinxu.mes.vo.DefectReasonVO;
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
 * 不良原因字典接口
 * <p>对应前端 defectReasonApi：page / options / save / delete。</p>
 */
@Tag(name = "不良原因字典", description = "H5 报工不良原因选择与后台字典维护")
@RestController
@RequestMapping("/defect-reason")
@RequiredArgsConstructor
public class DefectReasonController {

    private final DefectReasonService defectReasonService;

    /**
     * 分页查询不良原因
     */
    @Operation(summary = "不良原因分页查询")
    @GetMapping("/page")
    public R<PageResult<DefectReasonVO>> page(@RequestParam(defaultValue = "1") long page,
                                              @RequestParam(defaultValue = "20") long pageSize,
                                              @RequestParam(required = false) String keyword) {
        return R.ok(defectReasonService.page(page, pageSize, keyword));
    }

    /**
     * 不良原因下拉选项
     */
    @Operation(summary = "不良原因下拉选项")
    @GetMapping("/options")
    public R<List<DefectReasonVO>> options() {
        return R.ok(defectReasonService.options());
    }

    /**
     * 新增或更新不良原因
     */
    @Operation(summary = "不良原因新增或更新")
    @PostMapping
    public R<DefectReasonVO> save(@Valid @RequestBody DefectReasonSaveDTO dto) {
        return R.ok(defectReasonService.save(dto));
    }

    /**
     * 删除不良原因
     */
    @Operation(summary = "不良原因删除")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        defectReasonService.delete(id);
        return R.ok();
    }
}
