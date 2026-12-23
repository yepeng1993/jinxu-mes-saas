package com.jinxu.mes.agent.core;

import cn.dev33.satoken.stp.StpUtil;
import com.fasterxml.jackson.databind.JsonNode;
import com.jinxu.mes.agent.dto.AgentCapabilityVO;
import com.jinxu.mes.agent.spi.AgentCapabilities;
import com.jinxu.mes.agent.spi.AgentContext;
import com.jinxu.mes.agent.spi.AgentRequest;
import com.jinxu.mes.agent.spi.AgentResponse;
import com.jinxu.mes.agent.spi.AgentStatus;
import com.jinxu.mes.feature.FeatureToggleService;
import com.jinxu.mes.tenant.TenantContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 能力网关：业务侧调用能力的统一入口。
 *
 * <p>封装上下文构建、幂等、流水线调用，业务代码只需 {@code agentGateway.invoke(capability, payload)}，
 * 无需直接接触注册中心/执行器。</p>
 */
@Slf4j
@Component
public class AgentGateway {

    private final AgentInvoker invoker;
    private final AgentRegistry registry;
    private final AgentOrchestrator orchestrator;
    private final FeatureToggleService featureToggleService;

    /** 幂等结果缓存：key = idempotencyKey，仅缓存成功结果 */
    private final Map<String, AgentResponse> idempotencyCache = new ConcurrentHashMap<>();

    public AgentGateway(AgentInvoker invoker,
                        AgentRegistry registry,
                        AgentOrchestrator orchestrator,
                        FeatureToggleService featureToggleService) {
        this.invoker = invoker;
        this.registry = registry;
        this.orchestrator = orchestrator;
        this.featureToggleService = featureToggleService;
    }

    /**
     * 调用单个能力。
     *
     * @param capability 能力码
     * @param payload    业务 payload
     * @return 响应
     */
    public AgentResponse invoke(String capability, JsonNode payload) {
        return invoke(capability, payload, null);
    }

    /**
     * 调用单个能力（带幂等）。
     *
     * @param capability     能力码
     * @param payload        业务 payload
     * @param idempotencyKey 幂等键
     * @return 响应
     */
    public AgentResponse invoke(String capability, JsonNode payload, String idempotencyKey) {
        AgentContext ctx = buildContext();
        AgentRequest request = AgentRequest.of(capability, payload);
        fillIdentity(request, ctx);
        request.setIdempotencyKey(idempotencyKey);

        if (idempotencyKey != null) {
            AgentResponse cached = idempotencyCache.get(idempotencyKey);
            if (cached != null) {
                return cached;
            }
        }
        AgentResponse response = invoker.invoke(request, ctx);
        if (idempotencyKey != null && response.getStatus() != AgentStatus.FAIL) {
            idempotencyCache.put(idempotencyKey, response);
        }
        return response;
    }

    /**
     * 执行命名流水线。
     *
     * @param pipelineName 流水线名（drawing-to-budget / drawing-to-cost / full-chain）
     * @param payload      初始入参
     * @return 执行结果
     */
    public PipelineResult runPipeline(String pipelineName, JsonNode payload) {
        AgentContext ctx = buildContext();
        return switch (pipelineName) {
            case "drawing-to-budget" -> orchestrator.drawingToBudget(ctx, payload);
            case "drawing-to-cost" -> orchestrator.drawingToCost(ctx, payload);
            case "full-chain" -> orchestrator.fullChain(ctx, payload);
            default -> throw new com.jinxu.mes.common.exception.BizException(404, "未知流水线: " + pipelineName);
        };
    }

    /**
     * 列出当前租户可用的能力清单（供管理端/前端展示）。
     *
     * @return 能力清单
     */
    public List<AgentCapabilityVO> listCapabilities() {
        AgentContext ctx = buildContext();
        Set<String> enabled = ctx.getEnabledFeatures();
        List<AgentCapabilityVO> list = new ArrayList<>();
        for (RegisteredAgent r : registry.all()) {
            if (!r.getAgent().available() || !r.featurePass(enabled)) {
                continue;
            }
            AgentCapabilityVO vo = new AgentCapabilityVO();
            vo.setCapability(r.getAgent().capability());
            vo.setVersion(r.getVersion());
            vo.setProvider(r.getProvider());
            vo.setPriority(r.getPriority());
            vo.setFeatureCode(r.getFeatureCode());
            var meta = r.getAgent().meta();
            if (meta != null) {
                vo.setAsync(meta.isAsync());
                vo.setTimeoutMs(meta.getTimeoutMs());
                vo.setDependsOn(meta.getDependsOn());
            }
            list.add(vo);
        }
        return list;
    }

    /**
     * 构建执行上下文。
     *
     * @return 上下文
     */
    public AgentContext buildContext() {
        Long tenantId = TenantContext.getTenantId();
        return AgentContext.builder()
                .tenantId(tenantId)
                .userId(safeUserId())
                .traceId(UUID.randomUUID().toString())
                .enabledFeatures(featureToggleService.enabledFeatures(tenantId))
                .build();
    }

    private void fillIdentity(AgentRequest request, AgentContext ctx) {
        request.setTenantId(ctx.getTenantId());
        request.setUserId(ctx.getUserId());
        request.setTraceId(ctx.getTraceId());
    }

    private Long safeUserId() {
        Object loginId = StpUtil.getLoginIdDefaultNull();
        if (loginId instanceof Number n) {
            return n.longValue();
        }
        return null;
    }
}
