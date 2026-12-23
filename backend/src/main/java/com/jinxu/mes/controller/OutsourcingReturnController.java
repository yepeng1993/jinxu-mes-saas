package com.jinxu.mes.controller;

import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.common.result.R;
import com.jinxu.mes.dto.OutsourcingReturnCreateDTO;
import com.jinxu.mes.service.OutsourcingReturnService;
import com.jinxu.mes.vo.OutsourcingLossVO;
import com.jinxu.mes.vo.OutsourcingReturnVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 外协回料 Controller（OS_RECEIVE：加回库存、写正流水；含超回校验与损耗查询）
 */
@Tag(name = "外协回料", description = "外协回料登记与损耗统计")
@RestController
@RequestMapping("/outsourcing-return")
@RequiredArgsConstructor
public class OutsourcingReturnController {

    private final OutsourcingReturnService returnService;

    @Operation(summary = "分页查询")
    @GetMapping("/page")
    public R<PageResult<OutsourcingReturnVO>> page(@RequestParam(defaultValue = "1") long page,
                                                 @RequestParam(defaultValue = "20") long pageSize,
                                                 @RequestParam(required = false) String keyword,
                                                 @RequestParam(required = false) Long orderId,
                                                 @RequestParam(required = false) Long supplierId,
                                                 @RequestParam(required = false) Integer status) {
        return R.ok(returnService.page(page, pageSize, keyword, orderId, supplierId, status));
    }

    @Operation(summary = "损耗查询：发料数量 − 已回料数量")
    @GetMapping("/loss")
    public R<OutsourcingLossVO> loss(@RequestParam Long orderId) {
        return R.ok(returnService.loss(orderId));
    }

    @Operation(summary = "详情（含明细与损耗）")
    @GetMapping("/{id}")
    public R<OutsourcingReturnVO> get(@PathVariable Long id) {
        return R.ok(returnService.getById(id));
    }

    @Operation(summary = "新建外协回料单")
    @PostMapping
    public R<OutsourcingReturnVO> create(@RequestBody OutsourcingReturnCreateDTO dto) {
        return R.ok(returnService.create(dto));
    }

    @Operation(summary = "作废回料单（反向扣减库存）")
    @PostMapping("/{id}/cancel")
    public R<Void> cancel(@PathVariable Long id) {
        returnService.cancel(id);
        return R.ok();
    }
}
