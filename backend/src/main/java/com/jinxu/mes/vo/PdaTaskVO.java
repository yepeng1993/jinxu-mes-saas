package com.jinxu.mes.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * PDA 派工任务 VO
 */
@Data
public class PdaTaskVO {

    /** 派工任务ID */
    private Long taskId;

    /** 工单ID */
    private Long orderId;

    /** 工单编号 */
    private String orderNo;

    /** 工序名称 */
    private String processName;

    /** 计划数量 */
    private BigDecimal planQuantity;

    /** 已完成数量 */
    private BigDecimal finishedQty;

    /** 不良数量 */
    private BigDecimal defectQty;

    /** 任务状态：1=待接收 2=进行中 3=暂停 4=完成 */
    private Integer status;

    /** 任务状态名称 */
    private String statusName;

    /** 派工人员ID */
    private Long assigneeId;

    /** 是否为当前登录用户的任务（true=可直接开工/报工） */
    private Boolean owned;

    /** 是否可被当前用户领取（无主、待接收、前道未阻塞） */
    private Boolean claimable;

    /** 是否被前道工序联锁阻塞：true=前道未完工，不允许开工 */
    private Boolean interlockBlocked;

    /** 阻塞本任务的前道工序名称（未阻塞时为空） */
    private String blockedPrevProcessName;

    /** 阻塞本任务的前道工序序号（未阻塞时为空） */
    private Integer blockedPrevSeqNo;

    /** 当前登录用户是否具备强制开工权限（管理员/负责人） */
    private Boolean canForceStart;
}
