package com.jinxu.mes.enums;

import lombok.Getter;

/**
 * 消息涉及的业务单据类型枚举，对应 t_notify_message.biz_type。
 *
 * <p>用于标识这条消息指向哪一类业务单据，前端据此决定「去处理」跳转目标
 * 与详情页取数口径，避免在业务代码中散落魔法字符串。</p>
 *
 * @author jinxu
 */
@Getter
public enum NotifyBizTypeEnum {

    /** 生产工单 */
    PRODUCTION_ORDER("PRODUCTION_ORDER", "生产工单"),

    /** 派工任务 */
    ORDER_TASK("ORDER_TASK", "派工任务"),

    /** 报工记录 */
    ORDER_REPORT("ORDER_REPORT", "报工记录"),

    /** 质检单 */
    QC_ORDER("QC_ORDER", "质检单"),

    /** 不良记录 */
    DEFECT_RECORD("DEFECT_RECORD", "不良记录"),

    /** 销售订单 */
    SALES_ORDER("SALES_ORDER", "销售订单"),

    /** 送货单 */
    DELIVERY_NOTE("DELIVERY_NOTE", "送货单"),

    /** 采购订单 */
    PURCHASE_ORDER("PURCHASE_ORDER", "采购订单"),

    /** 采购入库单 */
    PURCHASE_RECEIPT("PURCHASE_RECEIPT", "采购入库单"),

    /** 库存 */
    STOCK("STOCK", "库存"),

    /** 入库单 */
    STOCK_IN("STOCK_IN", "入库单"),

    /** 领料出库单 */
    STOCK_OUT("STOCK_OUT", "领料出库单"),

    /** 盘点单 */
    STOCK_CHECK("STOCK_CHECK", "盘点单"),

    /** 余料台账 */
    REMNANT("REMNANT", "余料台账"),

    /** 外协 */
    OUTSOURCING("OUTSOURCING", "外协"),

    /** 外协发料单 */
    OUTSOURCING_ISSUE("OUTSOURCING_ISSUE", "外协发料单"),

    /** 外协回料单 */
    OUTSOURCING_RETURN("OUTSOURCING_RETURN", "外协回料单"),

    /** 外协费用单 */
    OUTSOURCING_FEE("OUTSOURCING_FEE", "外协费用单"),

    /** 模具档案 */
    MOLD("MOLD", "模具档案"),

    /** 模具领用/归还 */
    MOLD_USAGE("MOLD_USAGE", "模具领用/归还"),

    /** 模具维修 */
    MOLD_REPAIR("MOLD_REPAIR", "模具维修"),

    /** 计件工资 */
    WAGE("WAGE", "计件工资"),

    /** 成本核算 */
    COST("COST", "成本核算"),

    /** 系统（公告 / 账号安全等平台级消息） */
    SYSTEM("SYSTEM", "系统");

    /** 业务类型编码（t_notify_message.biz_type） */
    private final String code;

    /** 中文名称 */
    private final String label;

    NotifyBizTypeEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    /**
     * 按编码查找枚举（容错）。
     *
     * @param code 业务类型编码
     * @return 匹配的枚举，未匹配返回 {@code null}
     */
    public static NotifyBizTypeEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (NotifyBizTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
