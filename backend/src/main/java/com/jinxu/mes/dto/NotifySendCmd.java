package com.jinxu.mes.dto;

import com.jinxu.mes.enums.NotifyCategoryEnum;
import com.jinxu.mes.enums.NotifyHandleStatusEnum;
import com.jinxu.mes.enums.NotifyLevelEnum;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 站内消息投递命令。
 *
 * <p>业务 Service 通过 {@code NotifyService} 的三个投递方法传入本命令；
 * 与设计文档 5.1 的调用示例保持一致（链式 builder）。</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotifySendCmd {

    /** 分类（必填），决定是否计入角标与列表排序权重 */
    private NotifyCategoryEnum category;

    /** 优先级（必填），决定列表排序与前端视觉强调 */
    private NotifyLevelEnum level;

    /** 消息标题（必填，≤128 字符） */
    private String title;

    /** 消息正文（可空，≤512 字符） */
    private String content;

    /** 关联业务单据类型编码，取值见 {@link com.jinxu.mes.enums.NotifyBizTypeEnum}（传 getCode()） */
    private String bizType;

    /** 关联业务单据ID */
    private Long bizId;

    /** 关联业务单据编号快照 */
    private String bizNo;

    /** 前端跳转路由（绝对路径），为空表示无跳转 */
    private String route;

    /** 去重键：分类:事件码:业务对象ID:时间粒度；必填且租户内唯一 */
    private String dedupKey;

    /** 命中角色编码（按角色投递时由 sendToRole 回填，用于收件箱排查） */
    private String receiverRole;

    /** 收件箱初始处理状态；为空时默认 NONE（待办类应传 PENDING） */
    private NotifyHandleStatusEnum handleStatus;

    /** 去重键冲突时是否合并刷新内容（true=DO UPDATE，false=DO NOTHING） */
    @Builder.Default
    private boolean mergeOnConflict = false;
}
