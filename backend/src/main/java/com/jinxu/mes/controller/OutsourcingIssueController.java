package com.jinxu.mes.controller;

import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.common.result.R;
import com.jinxu.mes.dto.OutsourcingIssueCreateDTO;
import com.jinxu.mes.service.OutsourcingIssueService;
import com.jinxu.mes.vo.OutsourcingIssueVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 外协发料 Controller（OS_SEND：扣减库存、写负流水）
 */
@Tag(name = "外协发料", description = "外协发料登记，单价取移动加权均价")
@RestController
@RequestMapping("/outsourcing-issue")
@RequiredArgsConstructor
public class OutsourcingIssueController {

    private final OutsourcingIssueService issueService;

    @Operation(summary = "分页查询")
    @GetMapping("/page")
    public R<PageResult<OutsourcingIssueVO>> page(@RequestParam(defaultValue = "1") long page,
                                                @RequestParam(defaultValue = "20") long pageSize,
                                                @RequestParam(required = false) String keyword,
                                                @RequestParam(required = false) Long orderId,
                                                @RequestParam(required = false) Long supplierId,
                                                @RequestParam(required = false) Integer status) {
        return R.ok(issueService.page(page, pageSize, keyword, orderId, supplierId, status));
    }

    @Operation(summary = "详情（含明细）")
    @GetMapping("/{id}")
    public R<OutsourcingIssueVO> get(@PathVariable Long id) {
        return R.ok(issueService.getById(id));
    }

    @Operation(summary = "新建外协发料单")
    @PostMapping
    public R<OutsourcingIssueVO> create(@RequestBody OutsourcingIssueCreateDTO dto) {
        return R.ok(issueService.create(dto));
    }

    @Operation(summary = "作废发料单（反向加回库存）")
    @PostMapping("/{id}/cancel")
    public R<Void> cancel(@PathVariable Long id) {
        issueService.cancel(id);
        return R.ok();
    }
}
