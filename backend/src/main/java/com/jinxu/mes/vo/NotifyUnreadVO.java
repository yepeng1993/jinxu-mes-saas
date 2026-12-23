package com.jinxu.mes.vo;

import lombok.Data;

import java.util.Map;

/**
 * 未读消息统计视图对象（铃铛角标专用）。
 *
 * <p>与前端 Mock 契约一致：{@code { total, byCategory: { TODO, ALERT, BUSINESS, SYSTEM } }}。
 * {@code total} 为计入角标的分类之和（BUSINESS 是否计入受配置开关控制），
 * {@code byCategory} 始终返回各分类的真实未读数。</p>
 */
@Data
public class NotifyUnreadVO {

    /** 角标总数（>99 前端显示 99+） */
    private long total;

    /** 各分类未读数，key 为分类编码 */
    private Map<String, Long> byCategory;
}
