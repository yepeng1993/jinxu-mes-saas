package com.jinxu.mes.controller;

import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.common.result.R;
import com.jinxu.mes.dto.OutsourcingFeeAllocateDTO;
import com.jinxu.mes.dto.OutsourcingFeeCreateDTO;
import com.jinxu.mes.feature.FeatureEnabled;
import com.jinxu.mes.service.OutsourcingFeeService;
import com.jinxu.mes.vo.OutsourcingFeeAllocationVO;
import com.jinxu.mes.vo.OutsourcingFeeVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * ★ 外协费用 Controller（差异化：自动按工单分摊）
 */
@FeatureEnabled(featureCode = "OUTSOURCING_FEE", moduleName = "外协费用")
@Tag(name = "外协费用", description = "外协加工费登记 + 自动分摊")
@RestController
@RequestMapping("/outsourcing-fee")
@RequiredArgsConstructor
public class OutsourcingFeeController {

    private final OutsourcingFeeService feeService;

    @Operation(summary = "分页查询外协费用单")
    @GetMapping("/page")
    public R<PageResult<OutsourcingFeeVO>> page(@RequestParam(defaultValue = "1") long page,
                                              @RequestParam(defaultValue = "20") long pageSize) {
        return R.ok(feeService.page(page, pageSize));
    }

    @Operation(summary = "登记外协费用（带工单列表立即分摊）")
    @PostMapping
    public R<OutsourcingFeeVO> create(@Valid @RequestBody OutsourcingFeeCreateDTO dto) {
        return R.ok(feeService.create(dto));
    }

    @Operation(summary = "对一张费用单重新分摊")
    @PostMapping("/{feeId}/allocate")
    public R<List<OutsourcingFeeAllocationVO>> allocate(
            @PathVariable Long feeId,
            @RequestBody OutsourcingFeeAllocateDTO dto) {
        List<Long> orderIds = dto == null ? null : dto.getOrderIds();
        return R.ok(feeService.doAllocate(feeId, orderIds));
    }

    @Operation(summary = "查询某费用单分摊明细")
    @GetMapping("/{feeId}/allocations")
    public R<List<OutsourcingFeeAllocationVO>> allocations(@PathVariable Long feeId) {
        return R.ok(feeService.listAllocation(feeId));
    }

    @Operation(summary = "查询某工单已分摊外协费用")
    @GetMapping("/by-order/{orderId}")
    public R<List<OutsourcingFeeAllocationVO>> byOrder(@PathVariable Long orderId) {
        return R.ok(feeService.listByOrder(orderId));
    }
}
