package com.jinxu.mes.enums;

import lombok.Getter;

/**
 * 操作来源枚举，对应 t_flow_log.operator_type。
 *
 * <p>用于区分「人工操作」与「系统自动触发」，是审计追溯的重要维度。</p>
 *
 * @author jinxu
 */
@Getter
public enum FlowOperatorTypeEnum {

    /** 人工操作 */
    USER(1, "人工"),

    /** 系统自动触发（业务联动，如完工自动生成余料） */
    SYSTEM(2, "系统"),

    /** 定时任务触发 */
    SCHEDULED(3, "定时任务");

    /** 入库编码（t_flow_log.operator_type） */
    private final Integer code;

    /** 中文名称 */
    private final String desc;

    FlowOperatorTypeEnum(Integer code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    /**
     * 按编码查找枚举。
     *
     * @param code 操作来源编码
     * @return 匹配的枚举，未匹配返回 {@code null}
     */
    public static FlowOperatorTypeEnum of(Integer code) {
        if (code == null) {
            return null;
        }
        for (FlowOperatorTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
