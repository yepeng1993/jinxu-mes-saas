package com.jinxu.mes.controller;

import com.jinxu.mes.common.result.R;
import com.jinxu.mes.service.ProcessRouteService;
import com.jinxu.mes.vo.ProcessRouteItemVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 工艺路线 Controller
 * 按产品查询默认工艺路线的工序明细（前端展示）
 */
@Tag(name = "工艺路线", description = "产品工艺路线查询")
@RestController
@RequestMapping("/process-route")
@RequiredArgsConstructor
public class ProcessRouteController {

    private final ProcessRouteService processRouteService;

    @Operation(summary = "按产品查询默认工艺路线的工序明细（无默认取任意一条，按 seq_no 升序）")
    @GetMapping("/by-product/{productId}")
    public R<List<ProcessRouteItemVO>> byProduct(@PathVariable Long productId) {
        return R.ok(processRouteService.listRouteItemVOsByProduct(productId));
    }
}
