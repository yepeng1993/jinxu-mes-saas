package com.jinxu.mes.feature;

import java.lang.annotation.*;

/**
 * 行业包功能开关注解
 * 标记在 Controller 方法或类上，访问前会校验租户是否开启了该功能
 *
 * 使用示例:
 *   @FeatureEnabled(featureCode = "PLATE_MATERIAL", moduleName = "板材管理")
 *   @GetMapping("/plate/{id}")
 *   public R<MaterialDO> getPlate(@PathVariable Long id) { ... }
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface FeatureEnabled {

    /** 功能编码，对应 t_package_feature.feature_code */
    String featureCode();

    /** 模块中文名，用于报错提示 */
    String moduleName() default "";
}
