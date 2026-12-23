package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 站内消息收件箱，对应 t_notify_inbox。
 *
 * <p>每个收件人一行，已读/已办状态天然按人隔离；
 * category/level 冗余自消息主体，使「我的未读 + 按分类过滤」可走单表覆盖索引。</p>
 */
@Data @EqualsAndHashCode(callSuper = true) @TableName("t_notify_inbox")
public class NotifyInboxDO extends BaseDO {

    /** 消息主体ID */
    private Long messageId;

    /** 收件人ID */
    private Long receiverId;

    /** 命中角色编码（按角色投递时写入，便于排查），精确到人时为空 */
    private String receiverRole;

    /** 分类编码，冗余自消息主体 */
    private String category;

    /** 优先级编码，冗余自消息主体 */
    private String level;

    /** 是否已读 */
    private Boolean readFlag;

    /** 已读时间 */
    private LocalDateTime readTime;

    /** 处理状态：NONE无需处理/PENDING待处理/HANDLED已办，取值见 NotifyHandleStatusEnum */
    private String handleStatus;

    /** 处理（已办）时间 */
    private LocalDateTime handleTime;
}
