package com.jinxu.mes.assembler;

import com.jinxu.mes.entity.NotifyInboxDO;
import com.jinxu.mes.entity.NotifyMessageDO;
import com.jinxu.mes.vo.NotifyMessageVO;
import org.springframework.stereotype.Component;

/**
 * 站内消息 DO → VO 转换器（手写，不用 MapStruct）。
 *
 * <p>列表分页由 Mapper 的 JOIN 查询直接投影到 VO（正文截断、字段别名），
 * 本转换器用于详情等需要「收件箱 + 消息主体」整体装配的场景，返回全文正文。</p>
 */
@Component
public class NotifyAssembler {

    /**
     * 收件箱 + 消息主体 → 视图对象。
     *
     * @param inbox   收件箱记录（提供 id/已读/处理状态/创建时间）
     * @param message 消息主体（提供标题/正文/单据/路由/发送人）
     * @return 视图对象；入参任一为空返回 {@code null}
     */
    public NotifyMessageVO toVO(NotifyInboxDO inbox, NotifyMessageDO message) {
        if (inbox == null || message == null) {
            return null;
        }
        NotifyMessageVO vo = new NotifyMessageVO();
        vo.setId(inbox.getId());
        vo.setCategory(inbox.getCategory());
        vo.setLevel(inbox.getLevel());
        vo.setTitle(message.getTitle());
        vo.setContent(message.getContent());
        vo.setBizType(message.getBizType());
        vo.setBizNo(message.getBizNo());
        vo.setRoute(message.getRoute());
        vo.setSenderName(message.getSenderName());
        // 前端字段名为 read，这里把收件箱的 read_flag 映射过去
        vo.setReadFlag(Boolean.TRUE.equals(inbox.getReadFlag()));
        vo.setReadTime(inbox.getReadTime());
        vo.setCreateTime(inbox.getCreatedAt());
        vo.setHandleStatus(inbox.getHandleStatus());
        return vo;
    }
}
