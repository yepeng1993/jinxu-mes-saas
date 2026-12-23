package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 单据操作日志（只增不改不删） */
@Data @EqualsAndHashCode(callSuper = true) @TableName("t_flow_log")
public class FlowLogDO extends BaseDO {
    /** 单据类型，取值见 FlowBizTypeEnum */
    private String bizType;
    /** 单据ID */
    private Long bizId;
    /** 单据编号快照 */
    private String bizNo;
    /** 动作编码，取值见 FlowActionEnum */
    private String action;
    /** 动作说明（变更摘要） */
    private String content;
    /** 变更前状态码 */
    private String fromStatus;
    /** 变更后状态码 */
    private String toStatus;
    /** 操作人ID；系统操作时为空 */
    private Long operatorId;
    /** 操作人姓名快照 */
    private String operatorName;
    /** 操作来源：1=人工 2=系统 3=定时任务 */
    private Integer operatorType;
}
