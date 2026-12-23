package com.jinxu.mes.controller;

import com.jinxu.mes.common.result.R;
import com.jinxu.mes.service.FlowLogService;
import com.jinxu.mes.vo.FlowLogVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 单据操作日志接口。
 *
 * <p>只提供查询能力：日志表只增不改不删，不开放任何写入/修改/删除接口。</p>
 *
 * @author jinxu
 */
@Tag(name = "单据操作日志", description = "按单据查询操作时间线")
@RestController
@RequestMapping("/flow-log")
@RequiredArgsConstructor
public class FlowLogController {

    private final FlowLogService flowLogService;

    @Operation(summary = "按单据查询操作日志时间线")
    @GetMapping("/{bizType}/{bizId}")
    public R<List<FlowLogVO>> listByBiz(
            @Parameter(description = "单据类型，见 FlowBizTypeEnum") @PathVariable String bizType,
            @Parameter(description = "单据ID") @PathVariable Long bizId) {
        return R.ok(flowLogService.listByBiz(bizType, bizId));
    }
}
