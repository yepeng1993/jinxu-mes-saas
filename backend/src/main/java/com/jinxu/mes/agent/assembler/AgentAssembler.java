package com.jinxu.mes.agent.assembler;

import com.jinxu.mes.agent.core.PipelineResult;
import com.jinxu.mes.agent.core.StepResult;
import com.jinxu.mes.agent.dto.AgentInvocationLogVO;
import com.jinxu.mes.agent.dto.AgentInvokeVO;
import com.jinxu.mes.agent.dto.AgentPipelineStepVO;
import com.jinxu.mes.agent.dto.AgentPipelineVO;
import com.jinxu.mes.agent.entity.AgentInvocationLogDO;
import com.jinxu.mes.agent.spi.AgentResponse;

import java.util.ArrayList;

/**
 * 能力对象转换（SPI 响应/流水线结果/日志实体 → 对外 VO）。
 */
public final class AgentAssembler {

    private AgentAssembler() {
    }

    /**
     * 能力响应 → 调用 VO。
     *
     * @param response 能力响应
     * @return 调用 VO
     */
    public static AgentInvokeVO toInvokeVO(AgentResponse response) {
        AgentInvokeVO vo = new AgentInvokeVO();
        if (response == null) {
            return vo;
        }
        vo.setStatus(response.getStatus() == null ? null : response.getStatus().name());
        vo.setPayload(response.getPayload());
        vo.setArtifacts(response.getArtifacts() == null ? new ArrayList<>() : response.getArtifacts());
        vo.setWarnings(response.getWarnings() == null ? new ArrayList<>() : response.getWarnings());
        vo.setCost(response.getCost());
        return vo;
    }

    /**
     * 流水线结果 → 流水线 VO。
     *
     * @param result 流水线结果
     * @return 流水线 VO
     */
    public static AgentPipelineVO toPipelineVO(PipelineResult result) {
        AgentPipelineVO vo = new AgentPipelineVO();
        if (result == null) {
            return vo;
        }
        vo.setSuccess(result.isSuccess());
        vo.setArtifacts(result.getArtifacts() == null ? new ArrayList<>() : result.getArtifacts());
        vo.setFinalPayload(result.getFinalPayload());

        ArrayList<AgentPipelineStepVO> steps = new ArrayList<>();
        if (result.getSteps() != null) {
            for (StepResult step : result.getSteps()) {
                AgentPipelineStepVO s = new AgentPipelineStepVO();
                s.setCapability(step.getCapability());
                AgentResponse resp = step.getResponse();
                if (resp != null) {
                    s.setStatus(resp.getStatus() == null ? null : resp.getStatus().name());
                    s.setPayload(resp.getPayload());
                }
                steps.add(s);
            }
        }
        vo.setSteps(steps);
        return vo;
    }

    /**
     * 日志实体 → 日志 VO。
     *
     * @param entity 日志实体
     * @return 日志 VO
     */
    public static AgentInvocationLogVO toLogVO(AgentInvocationLogDO entity) {
        AgentInvocationLogVO vo = new AgentInvocationLogVO();
        vo.setId(entity.getId());
        vo.setTraceId(entity.getTraceId());
        vo.setCapability(entity.getCapability());
        vo.setProvider(entity.getProvider());
        vo.setVersion(entity.getVersion());
        vo.setStatus(entity.getStatus());
        vo.setCostMs(entity.getCostMs());
        vo.setCreatedAt(entity.getCreatedAt());
        return vo;
    }
}
