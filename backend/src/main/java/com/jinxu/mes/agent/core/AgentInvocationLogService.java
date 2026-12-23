package com.jinxu.mes.agent.core;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jinxu.mes.agent.entity.AgentInvocationLogDO;
import com.jinxu.mes.agent.mapper.AgentInvocationLogMapper;
import com.jinxu.mes.agent.spi.AgentRequest;
import com.jinxu.mes.agent.spi.AgentResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * 能力调用日志服务。
 *
 * <p>每次调用留痕：追踪、耗时、状态、成本。日志写入失败不影响主流程
 * （能力调用本身已成功/失败），仅记录告警。</p>
 */
@Slf4j
@Service
public class AgentInvocationLogService {

    private final AgentInvocationLogMapper mapper;
    private final ObjectMapper objectMapper;

    public AgentInvocationLogService(AgentInvocationLogMapper mapper, ObjectMapper objectMapper) {
        this.mapper = mapper;
        this.objectMapper = objectMapper;
    }

    /**
     * 记录一次能力调用。
     *
     * @param request  请求
     * @param response 响应
     * @param provider 实际提供者
     * @param version  实际版本
     * @param costMs   耗时
     */
    public void record(AgentRequest request, AgentResponse response, String provider, String version, long costMs) {
        try {
            AgentInvocationLogDO entity = new AgentInvocationLogDO();
            entity.setTenantId(request.getTenantId());
            entity.setTraceId(request.getTraceId());
            entity.setCapability(request.getCapability());
            entity.setProvider(provider);
            entity.setVersion(version);
            entity.setRequestHash(request.getIdempotencyKey());
            entity.setStatus(response.getStatus() == null ? null : response.getStatus().name());
            entity.setCostMs(costMs);
            entity.setCostMeta(objectMapper.writeValueAsString(response.getCost()));
            entity.setCreatedAt(LocalDateTime.now());
            mapper.insert(entity);
        } catch (Exception e) {
            log.warn("写能力调用日志失败, capability={}, traceId={}", request.getCapability(), request.getTraceId(), e);
        }
    }
}
