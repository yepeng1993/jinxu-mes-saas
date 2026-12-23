package com.jinxu.mes.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 工序防错联锁配置（前缀 jinxu.mes.interlock）
 * <p>控制「前道工序未完工不允许后道开工」这一防错规则的开关与豁免范围，
 * 所有开关均通过 application.yml 或环境变量调整，不写死在代码里。</p>
 */
@Data
@Component
@ConfigurationProperties(prefix = "jinxu.mes.interlock")
public class InterlockProperties {

    /** 联锁总开关：false 时不校验前道工序（部分客户不需要该约束时可整体关闭） */
    private boolean enabled = true;

    /** 允许强制开工（越过前道联锁）的用户角色类型，取值见 UserDO#roleType */
    private List<String> forceStartRoles = List.of("ADMIN", "BOSS");
}
