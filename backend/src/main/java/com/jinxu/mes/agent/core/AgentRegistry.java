package com.jinxu.mes.agent.core;

import com.jinxu.mes.agent.adapter.AgentAdapterFactory;
import com.jinxu.mes.agent.adapter.AgentConfig;
import com.jinxu.mes.agent.adapter.AgentProperties;
import com.jinxu.mes.agent.spi.AgentContext;
import com.jinxu.mes.agent.spi.MesAgent;
import com.jinxu.mes.common.exception.BizException;
import com.jinxu.mes.common.exception.ErrorMsg;
import com.jinxu.mes.feature.FeatureToggleService;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;

/**
 * 能力插件注册中心。
 *
 * <p>启动时：</p>
 * <ol>
 *   <li>扫描所有 {@link MesAgent} Bean（{@code @AgentComponent}）作为本地实现注册；</li>
 *   <li>遍历 {@link AgentProperties}，按 provider 经对应 {@link AgentAdapterFactory}
 *       创建外部实现（http / cloud / llm / mock）并注册。</li>
 * </ol>
 *
 * <p>解析时按「功能开关 → 可用性 → 版本兼容 → 优先级」选择实现，
 * 实现同一能力多实现（本地兜底 + 外部优先）的可插拔与降级。</p>
 */
@Slf4j
@Component
public class AgentRegistry {

    /** 能力码 → 已注册实现列表 */
    private final Map<String, List<RegisteredAgent>> agents = new ConcurrentHashMap<>();

    private final AgentProperties properties;
    private final FeatureToggleService featureToggleService;
    private final List<AgentAdapterFactory> adapterFactories;
    private final ObjectProvider<MesAgent<?, ?>> localAgentProvider;

    public AgentRegistry(AgentProperties properties,
                         FeatureToggleService featureToggleService,
                         List<AgentAdapterFactory> adapterFactories,
                         ObjectProvider<MesAgent<?, ?>> localAgentProvider) {
        this.properties = properties;
        this.featureToggleService = featureToggleService;
        this.adapterFactories = adapterFactories;
        this.localAgentProvider = localAgentProvider;
    }

    /**
     * 初始化：注册本地实现 + 配置驱动的外部实现。
     */
    @PostConstruct
    public void init() {
        // 1. 本地 Java 实现
        for (MesAgent<?, ?> bean : localAgents()) {
            register(new RegisteredAgent(bean, "local", bean.version(), 0, null));
        }
        // 2. 配置驱动外部实现
        Map<String, AgentAdapterFactory> factoryMap = adapterFactories.stream()
                .collect(Collectors.toMap(AgentAdapterFactory::provider, f -> f, (a, b) -> a));
        for (AgentConfig config : properties.getList()) {
            if (!config.isEnabled()) {
                log.info("跳过已关闭的能力实现: {}/{}", config.getCapability(), config.getProvider());
                continue;
            }
            if ("local".equalsIgnoreCase(config.getProvider())) {
                // 本地实现已由 Bean 扫描注册，此处仅复用优先级重注册
                registerLocalFromConfig(config, factoryMap);
                continue;
            }
            AgentAdapterFactory factory = factoryMap.get(config.getProvider());
            if (factory == null) {
                log.warn("未知的 provider[{}]，跳过能力[{}]", config.getProvider(), config.getCapability());
                continue;
            }
            MesAgent<?, ?> created = factory.create(config);
            if (created == null) {
                log.warn("适配器[{}]未创建能力[{}]的实现", config.getProvider(), config.getCapability());
                continue;
            }
            register(new RegisteredAgent(created, config.getProvider(), created.version(),
                    config.getPriority(), config.getFeatureCode(), config));
            log.info("注册能力实现: {} provider={} version={} priority={}",
                    config.getCapability(), config.getProvider(), created.version(), config.getPriority());
        }
        log.info("能力注册中心初始化完成，能力码: {}", agents.keySet());
    }

    /**
     * 注册一个能力实现。
     *
     * @param registered 注册项
     */
    public void register(RegisteredAgent registered) {
        agents.computeIfAbsent(registered.getAgent().capability(), k -> new CopyOnWriteArrayList<>())
                .add(registered);
    }

    /**
     * 解析某能力可用的实现。
     *
     * @param capability 能力码
     * @param version    期望版本（为空取最高优先）
     * @param ctx        执行上下文（携带租户与功能开关）
     * @return 选中的实现
     * @throws BizException 能力不存在或未开启
     */
    public MesAgent<?, ?> resolve(String capability, String version, AgentContext ctx) {
        return resolveRegistered(capability, version, ctx).getAgent();
    }

    /**
     * 解析某能力可用的注册项（含 provider/version 等元数据）。
     *
     * @param capability 能力码
     * @param version    期望版本（为空取最高优先）
     * @param ctx        执行上下文（携带租户与功能开关）
     * @return 选中的注册项
     * @throws BizException 能力不存在或未开启
     */
    public RegisteredAgent resolveRegistered(String capability, String version, AgentContext ctx) {
        List<RegisteredAgent> list = agents.get(capability);
        if (list == null || list.isEmpty()) {
            throw new BizException(404, ErrorMsg.agentNotFound(capability));
        }
        Set<String> enabled = resolveEnabledFeatures(ctx);

        List<RegisteredAgent> candidates = list.stream()
                .filter(a -> a.getAgent().available())
                .filter(a -> a.featurePass(enabled))
                .filter(a -> versionCompatible(version, a.getVersion()))
                .sorted(Comparator.comparingInt(RegisteredAgent::getPriority).reversed())
                .collect(Collectors.toList());

        if (candidates.isEmpty()) {
            throw new BizException(403, ErrorMsg.moduleNotOpened(capability));
        }
        return candidates.get(0);
    }

    /**
     * 列出某能力的全部注册实现（供管理端展示）。
     *
     * @param capability 能力码
     * @return 注册实现列表
     */
    public List<RegisteredAgent> list(String capability) {
        return agents.getOrDefault(capability, List.of());
    }

    /**
     * 列出全部已注册的能力码。
     *
     * @return 能力码集合
     */
    public Set<String> capabilities() {
        return agents.keySet();
    }

    /**
     * 列出全部注册项。
     *
     * @return 注册项列表
     */
    public List<RegisteredAgent> all() {
        return agents.values().stream().flatMap(List::stream).collect(Collectors.toList());
    }

    private void registerLocalFromConfig(AgentConfig config, Map<String, AgentAdapterFactory> factoryMap) {
        AgentAdapterFactory factory = factoryMap.get("local");
        if (factory == null) {
            return;
        }
        MesAgent<?, ?> created = factory.create(config);
        if (created != null) {
            register(new RegisteredAgent(created, "local", created.version(), config.getPriority(), config.getFeatureCode()));
        }
    }

    private List<MesAgent<?, ?>> localAgents() {
        return localAgentProvider.stream().collect(Collectors.toList());
    }

    private Set<String> resolveEnabledFeatures(AgentContext ctx) {
        if (ctx != null && ctx.getEnabledFeatures() != null) {
            return ctx.getEnabledFeatures();
        }
        Long tenantId = ctx == null ? null : ctx.getTenantId();
        return featureToggleService.enabledFeatures(tenantId);
    }

    /**
     * 版本兼容性：请求版本为空则兼容；否则主版本号一致即兼容。
     *
     * @param want 期望版本
     * @param actual 实际版本
     * @return {@code true} 兼容
     */
    private boolean versionCompatible(String want, String actual) {
        if (want == null || want.isEmpty()) {
            return true;
        }
        return major(want) == major(actual);
    }

    private int major(String version) {
        if (version == null) {
            return 0;
        }
        try {
            String head = version.split("[.]")[0];
            return Integer.parseInt(head);
        } catch (Exception e) {
            return 0;
        }
    }
}
