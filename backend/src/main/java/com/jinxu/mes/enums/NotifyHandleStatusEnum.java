package com.jinxu.mes.enums;

import lombok.Getter;

/**
 * 消息处理状态枚举，对应 t_notify_inbox.handle_status。
 *
 * <p>仅「待办」类需要闭环：收到为 {@code PENDING}，处理后置 {@code HANDLED}；
 * 预警/动态/公告为 {@code NONE}（处理即消失，无需单独状态）。</p>
 *
 * @author jinxu
 */
@Getter
public enum NotifyHandleStatusEnum {

    /** 无需处理 */
    NONE("NONE", "无需处理"),

    /** 待处理 */
    PENDING("PENDING", "待处理"),

    /** 已办 */
    HANDLED("HANDLED", "已办");

    /** 状态编码（落库值） */
    private final String code;

    /** 中文名称 */
    private final String label;

    NotifyHandleStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    /**
     * 按编码查找枚举（容错）。
     *
     * @param code 状态编码
     * @return 匹配的枚举，未匹配返回 {@code null}
     */
    public static NotifyHandleStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (NotifyHandleStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
