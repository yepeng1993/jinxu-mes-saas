package com.jinxu.mes.controller;

import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.common.result.R;
import com.jinxu.mes.dto.DefectRecordSaveDTO;
import com.jinxu.mes.service.DefectRecordService;
import com.jinxu.mes.vo.DefectRecordVO;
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
 * 不良记录接口（管理端 CRUD，均只操作当前租户数据）
 */
@Tag(name = "不良记录", description = "不良记录管理端 CRUD")
@RestController
@RequestMapping("/defect-record")
@RequiredArgsConstructor
public class DefectRecordController {

    private final DefectRecordService defectRecordService;

    @Operation(summary = "不良记录分页查询")
    @GetMapping("/page")
    public R<PageResult<DefectRecordVO>> page(@RequestParam(defaultValue = "1") long page,
                                              @RequestParam(defaultValue = "20") long pageSize,
                                              @RequestParam(required = false) String keyword) {
        return R.ok(defectRecordService.page(page, pageSize, keyword));
    }

    @Operation(summary = "不良记录详情")
    @GetMapping("/{id}")
    public R<DefectRecordVO> get(@PathVariable Long id) {
        return R.ok(defectRecordService.getById(id));
    }

    @Operation(summary = "不良记录新增或更新")
    @PostMapping
    public R<DefectRecordVO> save(@Valid @RequestBody DefectRecordSaveDTO dto) {
        return R.ok(defectRecordService.save(dto));
    }

    @Operation(summary = "不良记录删除")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        defectRecordService.delete(id);
        return R.ok();
    }
}
