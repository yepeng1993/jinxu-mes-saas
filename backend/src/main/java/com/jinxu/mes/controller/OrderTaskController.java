package com.jinxu.mes.controller;

import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.common.result.R;
import com.jinxu.mes.dto.OrderTaskSaveDTO;
import com.jinxu.mes.service.OrderTaskService;
import com.jinxu.mes.vo.OrderTaskVO;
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
 * 派工任务管理接口
 */
@Tag(name = "派工任务", description = "工序派工任务管理")
@RestController
@RequestMapping("/order-task")
@RequiredArgsConstructor
public class OrderTaskController {

    private final OrderTaskService orderTaskService;

    @Operation(summary = "派工任务分页查询")
    @GetMapping("/page")
    public R<PageResult<OrderTaskVO>> page(@RequestParam(defaultValue = "1") long page,
                                           @RequestParam(defaultValue = "20") long pageSize,
                                           @RequestParam(required = false) String keyword,
                                           @RequestParam(required = false) Integer status) {
        return R.ok(orderTaskService.page(page, pageSize, keyword, status));
    }

    @Operation(summary = "派工任务详情")
    @GetMapping("/{id}")
    public R<OrderTaskVO> get(@PathVariable Long id) {
        return R.ok(orderTaskService.getById(id));
    }

    @Operation(summary = "派工任务新增或更新")
    @PostMapping
    public R<OrderTaskVO> save(@Valid @RequestBody OrderTaskSaveDTO dto) {
        return R.ok(orderTaskService.save(dto));
    }

    @Operation(summary = "派工任务删除")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        orderTaskService.delete(id);
        return R.ok();
    }
}
