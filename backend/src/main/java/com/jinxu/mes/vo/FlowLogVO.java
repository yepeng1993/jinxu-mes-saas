package com.jinxu.mes.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 单据操作日志视图对象。
 *
 * <p>用于单据详情页的「操作日志」时间线展示。</p>
 *
 * @author jinxu
 */
@Data
public class FlowLogVO {

    /** 日志ID */
    private Long id;

    /** 动作编码 */
    private String action;

    /** 动作名称（中文，后端已翻译） */
    private String actionName;

    /** 动作说明（变更摘要） */
    private String content;

    /** 变更前状态码（由前端按单据类型字典翻译） */
    private String fromStatus;

    /** 变更后状态码（由前端按单据类型字典翻译） */
    private String toStatus;

    /** 操作人ID；系统操作时为空 */
    private Long operatorId;

    /** 操作人姓名快照 */
    private String operatorName;

    /** 操作来源：1=人工 2=系统 3=定时任务 */
    private Integer operatorType;

    /** 操作来源名称（中文，后端已翻译） */
    private String operatorTypeName;

    /** 操作时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;
}
