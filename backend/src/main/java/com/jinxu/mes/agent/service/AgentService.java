package com.jinxu.mes.agent.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jinxu.mes.agent.assembler.AgentAssembler;
import com.jinxu.mes.agent.core.AgentGateway;
import com.jinxu.mes.agent.dto.AgentCapabilityVO;
import com.jinxu.mes.agent.dto.AgentInvocationLogVO;
import com.jinxu.mes.agent.dto.AgentInvokeDTO;
import com.jinxu.mes.agent.dto.AgentInvokeVO;
import com.jinxu.mes.agent.dto.AgentPipelineDTO;
import com.jinxu.mes.agent.dto.AgentPipelineVO;
import com.jinxu.mes.agent.entity.AgentInvocationLogDO;
import com.jinxu.mes.agent.mapper.AgentInvocationLogMapper;
import com.jinxu.mes.agent.spi.AgentResponse;
import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 能力插件服务：对外提供能力清单、单能力调用、流水线执行与调用日志查询。
 *
 * <p>业务逻辑委托 {@link AgentGateway}，本层只做请求/响应对象转换与日志查询。</p>
 */
@Service
@RequiredArgsConstructor
public class AgentService {

    private final AgentGateway agentGateway;
    private final AgentInvocationLogMapper logMapper;

    /**
     * 当前租户可用能力清单。
     *
     * @return 能力清单
     */
    public List<AgentCapabilityVO> listCapabilities() {
        return agentGateway.listCapabilities();
    }

    /**
     * 调用单个能力。
     *
     * @param dto 调用请求
     * @return 调用响应
     */
    public AgentInvokeVO invoke(AgentInvokeDTO dto) {
        AgentResponse response = agentGateway.invoke(dto.getCapability(), dto.getPayload(), dto.getIdempotencyKey());
        return AgentAssembler.toInvokeVO(response);
    }

    /**
     * 执行命名流水线。
     *
     * @param dto 流水线请求
     * @return 流水线结果
     */
    public AgentPipelineVO runPipeline(AgentPipelineDTO dto) {
        return AgentAssembler.toPipelineVO(agentGateway.runPipeline(dto.getPipelineName(), dto.getPayload()));
    }

    /**
     * 能力调用日志分页（租户隔离，id 倒序）。
     *
     * @param page       页码
     * @param pageSize   每页大小
     * @param capability 能力码（可空，模糊匹配）
     * @param status     状态（可空，精确匹配）
     * @return 分页结果
     */
    public PageResult<AgentInvocationLogVO> pageLogs(long page, long pageSize, String capability, String status) {
        QueryWrapper<AgentInvocationLogDO> qw = new QueryWrapper<>();
        qw.eq("tenant_id", TenantContext.getTenantId());
        if (capability != null && !capability.isBlank()) {
            qw.like("capability", capability);
        }
        if (status != null && !status.isBlank()) {
            qw.eq("status", status);
        }
        qw.orderByDesc("id");
        Page<AgentInvocationLogDO> p = logMapper.selectPage(Page.of(page, pageSize), qw);
        List<AgentInvocationLogVO> list = p.getRecords().stream()
                .map(AgentAssembler::toLogVO)
                .collect(Collectors.toList());
        return PageResult.of(list, p.getTotal(), page, pageSize);
    }
}
