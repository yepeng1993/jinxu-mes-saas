package com.jinxu.mes.enums;

import lombok.Getter;

/**
 * 消息优先级枚举，对应 t_notify_message.level / t_notify_inbox.level。
 *
 * <p>级别决定列表排序与视觉强调：P0 紧急（红）、P1 重要（橙）、P2 普通（灰）。</p>
 *
 * @author jinxu
 */
@Getter
public enum NotifyLevelEnum {

    /** 紧急：已超期 / 已超限 / 影响账号安全 / 影响交期 */
    P0("P0", "紧急", 1),

    /** 重要：临近阈值（剩余 ≤1 天、冲次达 95%、低于安全库存） */
    P1("P1", "重要", 2),

    /** 普通：常规待办、业务动态、公告 */
    P2("P2", "普通", 3);

    /** 级别编码（落库值） */
    private final String code;

    /** 中文名称 */
    private final String label;

    /** 排序权重，值越小越靠前 */
    private final int sortWeight;

    NotifyLevelEnum(String code, String label, int sortWeight) {
        this.code = code;
        this.label = label;
        this.sortWeight = sortWeight;
    }

    /**
     * 按编码查找枚举（容错）。
     *
     * @param code 级别编码
     * @return 匹配的枚举，未匹配返回 {@code null}
     */
    public static NotifyLevelEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (NotifyLevelEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
