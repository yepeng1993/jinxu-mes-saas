package com.jinxu.mes.agent.core;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jinxu.mes.agent.entity.AgentRegistryDO;
import com.jinxu.mes.agent.mapper.AgentRegistryMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * 能力注册表落库同步。
 *
 * <p>启动就绪后，将配置驱动的外部能力实现（provider 非 local）持久化到
 * {@code t_agent_registry}，供管理端查看与审计。运行时解析仍以内存注册中心为准，
 * 落库失败不影响运行。</p>
 */
@Slf4j
@Service
public class AgentRegistrySyncService {

    /** 系统全局租户 ID */
    private static final long SYSTEM_TENANT = 0L;

    private final AgentRegistry registry;
    private final AgentRegistryMapper mapper;
    private final ObjectMapper objectMapper;

    public AgentRegistrySyncService(AgentRegistry registry, AgentRegistryMapper mapper, ObjectMapper objectMapper) {
        this.registry = registry;
        this.mapper = mapper;
        this.objectMapper = objectMapper;
    }

    /**
     * 应用就绪后同步注册表。
     */
    @EventListener(ApplicationReadyEvent.class)
    public void sync() {
        int count = 0;
        for (RegisteredAgent r : registry.all()) {
            if (r.getConfig() == null) {
                continue;
            }
            try {
                upsert(r);
                count++;
            } catch (Exception e) {
                log.warn("同步能力注册表失败, capability={}", r.getAgent().capability(), e);
            }
        }
        log.info("能力注册表落库同步完成，共 {} 条", count);
    }

    private void upsert(RegisteredAgent r) {
        AgentRegistryDO existing = mapper.selectOne(
                Wrappers.<AgentRegistryDO>lambdaQuery()
                        .eq(AgentRegistryDO::getCapability, r.getAgent().capability())
                        .eq(AgentRegistryDO::getTenantId, SYSTEM_TENANT)
                        .eq(AgentRegistryDO::getProvider, r.getProvider())
                        .last("limit 1"));
        AgentRegistryDO entity = existing != null ? existing : new AgentRegistryDO();
        entity.setTenantId(SYSTEM_TENANT);
        entity.setCapability(r.getAgent().capability());
        entity.setProvider(r.getProvider());
        entity.setVersion(r.getVersion());
        entity.setEndpoint(r.getConfig().getEndpoint());
        entity.setProtocol(r.getConfig().getProtocol());
        entity.setAuthType(r.getConfig().getAuth());
        entity.setConfigJson(objectMapper.valueToTree(r.getConfig().getConfig()).toString());
        entity.setFeatureCode(r.getFeatureCode());
        entity.setStatus(r.getAgent().available() ? 1 : 0);
        entity.setPriority(r.getPriority());
        LocalDateTime now = LocalDateTime.now();
        entity.setUpdateTime(now);
        if (existing == null) {
            entity.setCreateTime(now);
            entity.setDeleted(0);
            mapper.insert(entity);
        } else {
            mapper.updateById(entity);
        }
    }
}
