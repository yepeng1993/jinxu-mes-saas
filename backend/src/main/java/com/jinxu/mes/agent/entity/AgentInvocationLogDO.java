package com.jinxu.mes.agent.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 能力调用日志（t_agent_invocation_log）。
 *
 * <p>每次能力调用留痕：追踪、耗时、状态、成本，Agent 作为独立监控/告警单元。</p>
 */
@Data
@TableName("t_agent_invocation_log")
public class AgentInvocationLogDO implements Serializable {

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 租户 ID */
    private Long tenantId;

    /** 追踪 ID */
    private String traceId;

    /** 能力码 */
    private String capability;

    /** 提供者类型 */
    private String provider;

    /** 契约版本 */
    private String version;

    /** 幂等键 / 请求哈希 */
    private String requestHash;

    /** 调用状态：SUCCESS / NEED_CONFIRM / FAIL */
    private String status;

    /** 耗时（毫秒） */
    private Long costMs;

    /** 成本元数据 JSON */
    private String costMeta;

    /** 创建时间 */
    private LocalDateTime createdAt;
}
