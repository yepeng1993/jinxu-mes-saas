package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 站内消息主体（发件箱），对应 t_notify_message。
 *
 * <p>一条消息内容只存一份，多人接收时收件人见 {@link NotifyInboxDO}；
 * 消息内容不可变，唯一索引按 (tenant_id, dedup_key) 做去重与合并。</p>
 */
@Data @EqualsAndHashCode(callSuper = true) @TableName("t_notify_message")
public class NotifyMessageDO extends BaseDO {

    /** 分类编码：TODO待办/ALERT预警/BUSINESS业务动态/SYSTEM系统公告，取值见 NotifyCategoryEnum */
    private String category;

    /** 优先级编码：P0紧急/P1重要/P2普通，取值见 NotifyLevelEnum */
    private String level;

    /** 消息标题 */
    private String title;

    /** 消息正文（列表页会按需截断展示） */
    private String content;

    /** 关联业务单据类型，取值见 NotifyBizTypeEnum */
    private String bizType;

    /** 关联业务单据ID */
    private Long bizId;

    /** 关联业务单据编号快照 */
    private String bizNo;

    /** 前端跳转路由（绝对路径），为空表示无跳转 */
    private String route;

    /** 发送人ID；系统自动产生时为空 */
    private Long senderId;

    /** 发送人姓名快照，系统消息固定为「系统」 */
    private String senderName;

    /** 去重键：分类:事件码:业务对象ID:时间粒度，决定同一事件是否合并 */
    private String dedupKey;
}
