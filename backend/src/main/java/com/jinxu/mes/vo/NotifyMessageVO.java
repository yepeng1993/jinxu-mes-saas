package com.jinxu.mes.vo;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 站内消息列表/详情视图对象。
 *
 * <p>字段与前端 Mock（src/mock/notification.js）一一对应，前端只需把 import 换成
 * {@code @/api} 即可；其中已读字段对外序列化为 {@code read}（前端字段名），
 * 内部仍保持 {@code readFlag} 语义。</p>
 */
@Data
public class NotifyMessageVO {

    /** 收件箱ID（所有操作均基于它） */
    private Long id;

    /** 分类编码：TODO/ALERT/BUSINESS/SYSTEM */
    private String category;

    /** 级别编码：P0/P1/P2 */
    private String level;

    /** 标题 */
    private String title;

    /** 正文（列表页已按 60 字符截断，详情页为全文） */
    private String content;

    /** 关联业务单据类型 */
    private String bizType;

    /** 关联业务单据编号 */
    private String bizNo;

    /** 前端跳转路由，「去处理」的目标 */
    private String route;

    /** 发送人姓名，系统消息为「系统」 */
    private String senderName;

    /** 是否已读（对外 JSON 字段名为 read） */
    @JsonProperty("read")
    private Boolean readFlag;

    /** 已读时间 */
    private LocalDateTime readTime;

    /** 创建时间（对应前端 createTime） */
    private LocalDateTime createTime;

    /** 处理状态：NONE/PENDING/HANDLED（前端可据此把「去处理」换成「已处理」） */
    private String handleStatus;
}
