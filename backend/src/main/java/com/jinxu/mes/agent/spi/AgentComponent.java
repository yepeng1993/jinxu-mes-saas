package com.jinxu.mes.agent.spi;

import org.springframework.stereotype.Component;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 标注一个 {@link MesAgent} 为受容器管理的能力插件。
 *
 * <p>被标注的 Agent 会被 {@link com.jinxu.mes.agent.core.AgentRegistry}
 * 自动注册，并可由业务代码通过 {@link com.jinxu.mes.agent.core.AgentGateway}
 * 按能力码调用，无需手工装配。</p>
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Component
public @interface AgentComponent {

    /**
     * 显示名称（用于日志与管理端展示）。
     *
     * @return 名称
     */
    String value() default "";
}
