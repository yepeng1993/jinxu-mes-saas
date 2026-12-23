package com.jinxu.mes.agent.spi;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * 能力执行上下文。
 *
 * <p>聚合执行一次能力所需的租户、用户、追踪、功能开关与业务参数，
 * 使 Agent 实现无需反向依赖 Controller / Service 层。</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgentContext implements Serializable {

    /** 租户 ID */
    private Long tenantId;

    /** 操作人 ID */
    private Long userId;

    /** 追踪 ID，贯穿链路日志 */
    private String traceId;

    /** 当前租户已开启的能力/功能码集合，Agent 据此做降级与提示 */
    @Builder.Default
    private Set<String> enabledFeatures = Set.of();

    /** 业务参数（租户级配置、用户传入的选项等） */
    @Builder.Default
    private Map<String, Object> params = new HashMap<>();

    /**
     * 取业务参数，取不到返回 {@code null}。
     *
     * @param key 参数名
     * @return 参数值
     */
    public Object param(String key) {
        return params == null ? null : params.get(key);
    }
}
