package com.jinxu.mes.agent.impl;

import com.jinxu.mes.agent.spi.AgentComponent;
import com.jinxu.mes.agent.spi.AgentMeta;
import com.jinxu.mes.agent.spi.AgentRequest;
import com.jinxu.mes.agent.spi.AgentResponse;
import com.jinxu.mes.agent.spi.MesAgent;

import java.util.Set;

/**
 * 本地 Java 能力实现基类。
 *
 * <p>统一承载 {@link MesAgent} 的样板方法（capability / version / meta），
 * 子类只需声明能力码与版本、实现 {@link #execute}。
 * 具体子类需各自标注 {@link AgentComponent} 才能被容器扫描注册
 * （{@code @Component} 不是 {@code @Inherited} 注解，基类上的标注不会向下继承）。</p>
 *
 * @param <I> 请求类型（通常为 AgentRequest）
 * @param <O> 响应类型（通常为 AgentResponse）
 */
public abstract class AbstractLocalAgent<I extends AgentRequest, O extends AgentResponse> implements MesAgent<I, O> {

    @Override
    public String capability() {
        return capabilityCode();
    }

    @Override
    public String version() {
        return versionCode();
    }

    @Override
    public AgentMeta meta() {
        AgentMeta meta = new AgentMeta();
        meta.setDependsOn(dependsOn());
        return meta;
    }

    /**
     * 能力码，由子类实现。
     *
     * @return 能力码
     */
    protected abstract String capabilityCode();

    /**
     * 契约版本，由子类实现。
     *
     * @return 版本号
     */
    protected abstract String versionCode();

    /**
     * 依赖的能力码集合，默认无依赖。
     *
     * @return 依赖能力码集合
     */
    protected Set<String> dependsOn() {
        return Set.of();
    }
}
