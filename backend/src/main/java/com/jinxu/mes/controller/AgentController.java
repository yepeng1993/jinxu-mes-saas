package com.jinxu.mes.controller;

import com.jinxu.mes.agent.dto.AgentCapabilityVO;
import com.jinxu.mes.agent.dto.AgentInvocationLogVO;
import com.jinxu.mes.agent.dto.AgentInvokeDTO;
import com.jinxu.mes.agent.dto.AgentInvokeVO;
import com.jinxu.mes.agent.dto.AgentPipelineDTO;
import com.jinxu.mes.agent.dto.AgentPipelineVO;
import com.jinxu.mes.agent.service.AgentService;
import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.common.result.R;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 能力插件接口（能力清单 / 单能力调用 / 流水线执行 / 调用日志）。
 */
@Tag(name = "能力插件", description = "Agent 能力清单、调用与流水线")
@RestController
@RequestMapping("/agent")
@RequiredArgsConstructor
public class AgentController {

    private final AgentService agentService;

    @Operation(summary = "当前租户可用能力清单")
    @GetMapping("/capabilities")
    public R<List<AgentCapabilityVO>> capabilities() {
        return R.ok(agentService.listCapabilities());
    }

    @Operation(summary = "调用单个能力")
    @PostMapping("/invoke")
    public R<AgentInvokeVO> invoke(@Valid @RequestBody AgentInvokeDTO dto) {
        return R.ok(agentService.invoke(dto));
    }

    @Operation(summary = "执行能力流水线")
    @PostMapping("/pipeline")
    public R<AgentPipelineVO> pipeline(@Valid @RequestBody AgentPipelineDTO dto) {
        return R.ok(agentService.runPipeline(dto));
    }

    @Operation(summary = "能力调用日志分页")
    @GetMapping("/logs/page")
    public R<PageResult<AgentInvocationLogVO>> logs(@RequestParam(defaultValue = "1") long page,
                                                    @RequestParam(defaultValue = "20") long pageSize,
                                                    @RequestParam(required = false) String capability,
                                                    @RequestParam(required = false) String status) {
        return R.ok(agentService.pageLogs(page, pageSize, capability, status));
    }
}
