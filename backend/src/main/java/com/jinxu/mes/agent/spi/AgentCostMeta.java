package com.jinxu.mes.agent.spi;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 能力执行成本元数据。
 *
 * <p>用于：调用日志留痕、成本核算（如云函数费用分摊到租户/单据）、
 * 以及前端展示本次测算的"算力/资源"消耗。</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgentCostMeta implements Serializable {

    /** 执行耗时（毫秒） */
    private long costMs;

    /** 消耗 token 数（仅 LLM 类能力使用，非 LLM 能力为 0） */
    private int tokens;

    /** 资源规格（云函数实例规格/内存档位，用于费用核算） */
    private String resource;

    /** 本次执行费用（元），可由云函数报价估算 */
    private BigDecimal fee;
}
