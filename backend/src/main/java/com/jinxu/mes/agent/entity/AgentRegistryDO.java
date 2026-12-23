package com.jinxu.mes.agent.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 能力插件注册表（t_agent_registry）。
 *
 * <p>记录能力实现的注册信息，用于管理端查看与审计；运行时解析以内存注册中心
 * {@link com.jinxu.mes.agent.core.AgentRegistry} 为准。</p>
 *
 * <p>{@code tenantId = 0} 表示系统级/全局注册（配置驱动的外部实现）；
 * 具体租户的覆盖注册使用真实租户 ID。</p>
 */
@Data
@TableName("t_agent_registry")
public class AgentRegistryDO implements Serializable {

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 租户 ID（0 = 系统全局） */
    private Long tenantId;

    /** 能力码 */
    private String capability;

    /** 提供者类型：local / http / cloud / llm / mock */
    private String provider;

    /** 契约版本 */
    private String version;

    /** 服务地址（http/cloud/llm） */
    private String endpoint;

    /** 调用协议 */
    private String protocol;

    /** 认证方式 */
    private String authType;

    /** 配置 JSON（超时/重试/参数） */
    private String configJson;

    /** 绑定功能开关码 */
    private String featureCode;

    /** 状态：1 启用 / 0 停用 */
    private Integer status;

    /** 优先级，数值越大越优先 */
    private Integer priority;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 逻辑删除 */
    @TableLogic
    private Integer deleted;
}
