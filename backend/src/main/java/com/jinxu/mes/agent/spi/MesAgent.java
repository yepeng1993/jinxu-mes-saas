package com.jinxu.mes.agent.spi;

import java.util.List;

/**
 * 能力插件（Agent）统一 SPI。
 *
 * <p>Agent = 能力插件，而非 LLM 智能体。绝大多数金序能力（图纸解析、用料预算、
 * 成本测算、报价、工单生成）是<b>确定性计算</b>，以统一契约接入，实现层可插拔
 * （Java 本地 / Python 微服务 / 云函数 / 可选 LLM）。</p>
 *
 * <p>泛型 {@code I}/{@code O} 用于表达具体能力对信封的细化：
 * 绝大多数实现直接以 {@link AgentRequest} / {@link AgentResponse}
 * 作为输入输出信封，payload 用 JSON Schema 约束。</p>
 *
 * @param <I> 请求信封类型（通常为 {@link AgentRequest}）
 * @param <O> 响应信封类型（通常为 {@link AgentResponse}）
 */
public interface MesAgent<I extends AgentRequest, O extends AgentResponse> {

    /**
     * 能力码，唯一且稳定（取值见 {@link AgentCapabilities}）。
     *
     * @return 能力码
     */
    String capability();

    /**
     * 契约版本，语义化版本（如 {@code "1.0"}）。
     *
     * @return 契约版本
     */
    String version();

    /**
     * 元数据：同步/异步、超时、payload schema、依赖的上游能力码。
     *
     * @return 元数据
     */
    AgentMeta meta();

    /**
     * 执行能力。
     *
     * @param input 输入信封（含业务 payload）
     * @param ctx   执行上下文（租户、用户、追踪、能力开关、业务参数）
     * @return 输出信封（含产物 payload、产物文件、告警、成本）
     */
    O execute(I input, AgentContext ctx);

    /**
     * 可用性 / 健康探测。
     *
     * <p>默认恒为可用；HTTP/云函数类适配器在实例注册时或每次调用前
     * 按需覆写，用于快速剔除不可用实现。</p>
     *
     * @return {@code true} 表示当前可用
     */
    default boolean available() {
        return true;
    }
}
