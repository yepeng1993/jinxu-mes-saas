package com.jinxu.mes.enums;

import lombok.Getter;

/**
 * 单据类型枚举，对应 t_flow_log.biz_type。
 *
 * <p>用于标识操作日志归属于哪一类业务单据，前端据此选择对应的状态字典
 * 与详情页跳转地址。</p>
 *
 * @author jinxu
 */
@Getter
public enum FlowBizTypeEnum {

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

    /** 入库单 */
    STOCK_IN("STOCK_IN", "入库单"),

    /** 领料出库单 */
    STOCK_OUT("STOCK_OUT", "领料出库单"),

    /** 盘点单 */
    STOCK_CHECK("STOCK_CHECK", "盘点单"),

    /** 废料单 */
    WASTE("WASTE", "废料单"),

    /** 余料台账 */
    REMNANT("REMNANT", "余料台账"),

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
    WAGE_RECORD("WAGE_RECORD", "计件工资"),

    /** 系统用户 */
    SYS_USER("SYS_USER", "系统用户");

    /** 入库编码（t_flow_log.biz_type） */
    private final String code;

    /** 中文名称 */
    private final String desc;

    FlowBizTypeEnum(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    /**
     * 按编码查找枚举。
     *
     * @param code 单据类型编码
     * @return 匹配的枚举，未匹配返回 {@code null}
     */
    public static FlowBizTypeEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (FlowBizTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
