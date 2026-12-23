package com.jinxu.mes.enums;

import lombok.Getter;

/**
 * 操作动作枚举，对应 t_flow_log.action。
 *
 * <p>承载「做了什么」的语义，避免在业务代码中散落魔法字符串。</p>
 *
 * @author jinxu
 */
@Getter
public enum FlowActionEnum {

    /** 新建 */
    CREATE("CREATE", "新建"),

    /** 修改 */
    UPDATE("UPDATE", "修改"),

    /** 删除 */
    DELETE("DELETE", "删除"),

    /** 作废 */
    CANCEL("CANCEL", "作废"),

    /** 确认 */
    CONFIRM("CONFIRM", "确认"),

    /** 审核 */
    AUDIT("AUDIT", "审核"),

    /** 派工 */
    DISPATCH("DISPATCH", "派工"),

    /** 开工 */
    START("START", "开工"),

    /** 暂停 */
    PAUSE("PAUSE", "暂停"),

    /** 完工 */
    FINISH("FINISH", "完工"),

    /** 报工 */
    REPORT("REPORT", "报工"),

    /** 入库 */
    STOCK_IN("STOCK_IN", "入库"),

    /** 出库 */
    STOCK_OUT("STOCK_OUT", "出库"),

    /** 发货 */
    SHIP("SHIP", "发货"),

    /** 签收 */
    SIGN("SIGN", "签收"),

    /** 生成工单 */
    GENERATE_ORDER("GENERATE_ORDER", "生成工单"),

    /** 外协发料 */
    ISSUE_MATERIAL("ISSUE_MATERIAL", "外协发料"),

    /** 外协回料 */
    RETURN_MATERIAL("RETURN_MATERIAL", "外协回料"),

    /** 费用分摊 */
    ALLOCATE("ALLOCATE", "费用分摊"),

    /** 登记 */
    REGISTER("REGISTER", "登记"),

    /** 领用 */
    USE("USE", "领用"),

    /** 归还 */
    RETURN("RETURN", "归还"),

    /** 报废 */
    SCRAP("SCRAP", "报废"),

    /** 转移 */
    TRANSFER("TRANSFER", "转移"),

    /** 盘点 */
    CHECK("CHECK", "盘点"),

    /** 维修 */
    REPAIR("REPAIR", "维修"),

    /** 启用 */
    ENABLE("ENABLE", "启用"),

    /** 禁用 */
    DISABLE("DISABLE", "禁用"),

    /** 冻结 */
    FREEZE("FREEZE", "冻结"),

    /** 解冻 */
    UNFREEZE("UNFREEZE", "解冻"),

    /** 重置密码 */
    RESET_PASSWORD("RESET_PASSWORD", "重置密码"),

    /** 批量导入 */
    IMPORT("IMPORT", "批量导入"),

    /** 批量导出 */
    EXPORT("EXPORT", "批量导出");

    /** 入库编码（t_flow_log.action） */
    private final String code;

    /** 中文名称 */
    private final String desc;

    FlowActionEnum(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    /**
     * 按编码查找枚举。
     *
     * @param code 动作编码
     * @return 匹配的枚举，未匹配返回 {@code null}
     */
    public static FlowActionEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (FlowActionEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
