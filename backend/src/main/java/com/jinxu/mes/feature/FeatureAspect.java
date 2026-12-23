package com.jinxu.mes.feature;

import com.jinxu.mes.common.exception.BizException;
import com.jinxu.mes.common.exception.ErrorMsg;
import com.jinxu.mes.tenant.TenantContext;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;

/**
 * 行业包功能开关切面
 * 检查当前租户是否开启了 @FeatureEnabled 指定的功能，开关读取委托给 {@link FeatureToggleService}
 */
@Slf4j
@Aspect
@Component
public class FeatureAspect {

    private final FeatureToggleService featureToggleService;

    public FeatureAspect(FeatureToggleService featureToggleService) {
        this.featureToggleService = featureToggleService;
    }

    @Around("@annotation(featureEnabled) || @within(featureEnabled)")
    public Object check(ProceedingJoinPoint pjp, FeatureEnabled featureEnabled) throws Throwable {
        Long tenantId = TenantContext.getTenantId();
        String featureCode = featureEnabled.featureCode();

        if (!featureToggleService.isEnabled(tenantId, featureCode)) {
            String moduleName = featureEnabled.moduleName().isEmpty() ? featureCode : featureEnabled.moduleName();
            throw new BizException(403, ErrorMsg.moduleNotOpened(moduleName));
        }

        return pjp.proceed();
    }
}
