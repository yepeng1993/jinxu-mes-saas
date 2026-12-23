package com.jinxu.mes.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 站内消息通知中心配置（前缀 jinxu.mes.notify）。
 *
 * <p>设计对标 {@link PieceworkProperties}：所有开关与阈值均通过 application.yml 或环境变量
 * 调整，不写死在代码里。{@code enabled=false} 时所有投递静默跳过（不抛异常、不打 error），
 * 与「报工自动计件」的静默跳过策略保持一致。</p>
 */
@Data
@Component
@ConfigurationProperties(prefix = "jinxu.mes.notify")
public class NotifyProperties {

    /** 总开关：false 时所有投递静默 return */
    private boolean enabled = true;

    /** 业务动态（BUSINESS）是否计入铃铛角标；默认不计入，避免角标变成流水计数器 */
    private boolean businessCountInBadge = false;

    /** 交期临近时允许的最大完工进度（低于该值触发「交期临近」预警） */
    private double overdueRatio = 0.7;

    /** 模具冲次预警比例（累计冲次 ≥ 上限 × 该值即预警） */
    private double moldStrokeRatio = 0.95;

    /** 不良率阈值（单工单不良率超过该值即预警） */
    private double defectRateThreshold = 0.05;

    /** 余料闲置天数（超过该天数未处置即提醒） */
    private int remnantIdleDays = 30;

    /** 已读消息保留天数，超过后由归档任务逻辑删除 */
    private int keepReadDays = 90;
}
