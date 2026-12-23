package com.jinxu.mes.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 计件工资配置（前缀 jinxu.mes.piecework）
 * <p>控制「报工自动计件」这一能力的总开关。开启时，报工若关联了带负责人的派工任务，
 * 且对应工序配置了大于 0 的工价，则在同一事务内自动生成一条计件工资记录；
 * 关闭时仅写报工记录，不生成任何计件工资记录。所有开关均通过 application.yml
 * 或环境变量调整，不写死在代码里。</p>
 */
@Data
@Component
@ConfigurationProperties(prefix = "jinxu.mes.piecework")
public class PieceworkProperties {

    /** 自动计件总开关：false 时报工不生成计件工资记录 */
    private boolean autoEnabled = true;
}
