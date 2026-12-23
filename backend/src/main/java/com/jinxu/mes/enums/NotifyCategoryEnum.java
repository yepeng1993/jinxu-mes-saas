package com.jinxu.mes.enums;

import lombok.Getter;

/**
 * 消息分类枚举，对应 t_notify_message.category / t_notify_inbox.category。
 *
 * <p>归纳原则：按「要不要我动手」切分，而不是按业务模块切分——
 * 用户需要的是一个待办清单，而不是一堆目录。</p>
 *
 * <p>关键取舍：{@code BUSINESS}（业务动态）默认不计入角标。若把每次报工、每次库存变动
 * 都算进未读，角标会瞬间变成 999+ 而完全失去信号价值；角标只应代表「等着我处理的事」。</p>
 *
 * @author jinxu
 */
@Getter
public enum NotifyCategoryEnum {

    /** 待办：必须由我发起/审批/确认，不做则流程卡住 */
    TODO("TODO", "待办", true, 1),

    /** 预警：系统算出来的风险，不需审批但需关注（超期/超限/低于安全库存） */
    ALERT("ALERT", "预警", true, 2),

    /** 业务动态：我经手的单据产生的流转结果，知会性质，默认不计入角标 */
    BUSINESS("BUSINESS", "业务动态", false, 3),

    /** 系统公告：与具体业务无关的平台级消息（版本、维护、账号安全、租户到期） */
    SYSTEM("SYSTEM", "系统公告", true, 4);

    /** 分类编码（落库值） */
    private final String code;

    /** 中文名称 */
    private final String label;

    /** 是否计入铃铛角标；BUSINESS 为 false，实际是否计入还受配置开关控制 */
    private final boolean canCountUnread;

    /** 列表排序权重，值越小越靠前（TODO &gt; ALERT &gt; BUSINESS &gt; SYSTEM） */
    private final int sortWeight;

    NotifyCategoryEnum(String code, String label, boolean canCountUnread, int sortWeight) {
        this.code = code;
        this.label = label;
        this.canCountUnread = canCountUnread;
        this.sortWeight = sortWeight;
    }

    /**
     * 按编码查找枚举（容错）。
     *
     * @param code 分类编码
     * @return 匹配的枚举，未匹配返回 {@code null}
     */
    public static NotifyCategoryEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (NotifyCategoryEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
