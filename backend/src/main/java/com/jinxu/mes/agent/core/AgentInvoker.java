package com.jinxu.mes.agent.core;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.jinxu.mes.agent.spi.AgentContext;
import com.jinxu.mes.agent.spi.AgentCostMeta;
import com.jinxu.mes.agent.spi.AgentRequest;
import com.jinxu.mes.agent.spi.AgentResponse;
import com.jinxu.mes.agent.spi.AgentStatus;
import com.jinxu.mes.agent.spi.MesAgent;
import com.jinxu.mes.common.exception.BizException;
import com.jinxu.mes.common.exception.ErrorMsg;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;

/**
 * 能力执行器：解析实现 → 执行 → 计时 → 留痕。
 *
 * <p>对业务暴露同步 {@link #invoke} 与异步 {@link #invokeAsync} 两种调用；
 * 实现异常统一兜底为 {@link AgentStatus#FAIL} 响应（不向外抛技术异常），
 * 但「能力不存在/未开启」这类契约类错误仍以 {@link BizException} 抛出。</p>
 */
@Slf4j
@Component
public class AgentInvoker {

    private final AgentRegistry registry;
    private final AgentInvocationLogService logService;
    private final ExecutorService asyncExecutor;

    public AgentInvoker(AgentRegistry registry,
                        AgentInvocationLogService logService,
                        @Qualifier("agentAsyncExecutor") ExecutorService asyncExecutor) {
        this.registry = registry;
        this.logService = logService;
        this.asyncExecutor = asyncExecutor;
    }

    /**
     * 同步执行一次能力调用。
     *
     * @param request 请求信封
     * @param ctx     执行上下文
     * @return 响应信封
     */
    @SuppressWarnings("unchecked")
    public AgentResponse invoke(AgentRequest request, AgentContext ctx) {
        RegisteredAgent registered = registry.resolveRegistered(request.getCapability(), request.getVersion(), ctx);
        MesAgent<AgentRequest, AgentResponse> agent = (MesAgent<AgentRequest, AgentResponse>) registered.getAgent();

        long start = System.currentTimeMillis();
        AgentResponse response;
        try {
            response = agent.execute(request, ctx);
            if (response == null) {
                response = AgentResponse.builder().status(AgentStatus.SUCCESS).build();
            }
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            log.error("能力[{}]执行异常", request.getCapability(), e);
            response = AgentResponse.fail(errorPayload(e.getMessage()));
        }
        long costMs = System.currentTimeMillis() - start;
        if (response.getCost() == null) {
            response.setCost(AgentCostMeta.builder().costMs(costMs).resource(agent.meta() == null ? null : agent.meta().getPayloadSchema()).build());
        } else {
            response.getCost().setCostMs(costMs);
        }
        logService.record(request, response, registered.getProvider(), registered.getVersion(), costMs);
        return response;
    }

    /**
     * 异步执行一次能力调用（用于大件量套料等长任务，返回结果后由调用方轮询/回调）。
     *
     * @param request 请求信封
     * @param ctx     执行上下文
     * @return 异步结果
     */
    public CompletableFuture<AgentResponse> invokeAsync(AgentRequest request, AgentContext ctx) {
        return CompletableFuture.supplyAsync(() -> invoke(request, ctx), asyncExecutor);
    }

    private ObjectNode errorPayload(String message) {
        return com.jinxu.mes.agent.core.support.AgentPayloads.error(message);
    }
}
