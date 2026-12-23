package com.jinxu.mes.agent.spi;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.io.Serializable;
import java.util.Set;

/**
 * 能力元数据（声明该能力的执行方式与依赖）。
 */
@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class AgentMeta implements Serializable {

    /** 是否异步执行：大件量套料等长任务置 {@code true}，由编排器统一 await */
    @Builder.Default
    private boolean async = false;

    /** 单次调用超时（毫秒），执行器据此截断外部调用 */
    @Builder.Default
    private long timeoutMs = 60_000L;

    /** payload schema 版本标识，对应契约文档的 schema 版本 */
    private String payloadSchema;

    /** 依赖的上游能力码（无依赖为空集）；编排器据此保证入参映射顺序 */
    @Builder.Default
    private Set<String> dependsOn = Set.of();
}
