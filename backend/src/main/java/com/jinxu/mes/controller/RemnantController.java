package com.jinxu.mes.controller;

import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.common.result.R;
import com.jinxu.mes.dto.RemnantCreateDTO;
import com.jinxu.mes.dto.RemnantMatchDTO;
import com.jinxu.mes.feature.FeatureEnabled;
import com.jinxu.mes.service.RemnantService;
import com.jinxu.mes.vo.RemnantMatchVO;
import com.jinxu.mes.vo.RemnantVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * ★ 余料台账 Controller（核心差异化模块）
 * 功能开关：REMNANT_LEDGER
 */
@FeatureEnabled(featureCode = "REMNANT_LEDGER", moduleName = "余料台账")
@Tag(name = "余料台账", description = "下料余料自动/手动登记、转移、领用")
@RestController
@RequestMapping("/remnant")
@RequiredArgsConstructor
public class RemnantController {

    private final RemnantService remnantService;

    @Operation(summary = "分页查询")
    @GetMapping("/page")
    public R<PageResult<RemnantVO>> page(@RequestParam(defaultValue = "1") long page,
                                        @RequestParam(defaultValue = "20") long pageSize,
                                        @RequestParam(required = false) Long sourceOrderId,
                                        @RequestParam(required = false) Long materialId,
                                        @RequestParam(required = false) Integer status,
                                        @RequestParam(required = false) String keyword) {
        return R.ok(remnantService.page(page, pageSize, sourceOrderId, materialId, status, keyword));
    }

    @Operation(summary = "详情")
    @GetMapping("/{id}")
    public R<RemnantVO> get(@PathVariable Long id) {
        return R.ok(remnantService.getById(id));
    }

    @Operation(summary = "按来源工单查询可用余料")
    @GetMapping("/available/{orderId}")
    public R<List<RemnantVO>> availableByOrder(@PathVariable Long orderId) {
        return R.ok(remnantService.listAvailableBySourceOrder(orderId));
    }

    @Operation(summary = "余料优先选料（按零件尺寸匹配可用余料）")
    @PostMapping("/match")
    public R<List<RemnantMatchVO>> match(@RequestBody @Valid RemnantMatchDTO dto) {
        return R.ok(remnantService.match(dto));
    }

    @Operation(summary = "手动登记余料")
    @PostMapping
    public R<RemnantVO> manualCreate(@RequestBody RemnantCreateDTO remnant) {
        return R.ok(remnantService.manualCreate(remnant));
    }

    @Operation(summary = "转移库位")
    @PostMapping("/{id}/transfer")
    public R<Void> transfer(@PathVariable Long id,
                            @RequestParam Long warehouseId,
                            @RequestParam(required = false) Long locationId) {
        remnantService.transfer(id, warehouseId, locationId);
        return R.ok();
    }

    @Operation(summary = "报废")
    @PostMapping("/{id}/scrap")
    public R<Void> scrap(@PathVariable Long id) {
        remnantService.scrap(id);
        return R.ok();
    }
}
