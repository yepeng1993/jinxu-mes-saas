package com.jinxu.mes.service;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jinxu.mes.assembler.NotifyAssembler;
import com.jinxu.mes.common.exception.BizException;
import com.jinxu.mes.common.exception.NotFoundException;
import com.jinxu.mes.common.exception.ErrorMsg;
import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.config.NotifyProperties;
import com.jinxu.mes.dto.NotifyPublishDTO;
import com.jinxu.mes.dto.NotifySendCmd;
import com.jinxu.mes.entity.NotifyInboxDO;
import com.jinxu.mes.entity.NotifyMessageDO;
import com.jinxu.mes.entity.UserDO;
import com.jinxu.mes.enums.NotifyBizTypeEnum;
import com.jinxu.mes.enums.NotifyCategoryEnum;
import com.jinxu.mes.enums.NotifyHandleStatusEnum;
import com.jinxu.mes.enums.NotifyLevelEnum;
import com.jinxu.mes.mapper.NotifyInboxMapper;
import com.jinxu.mes.mapper.NotifyMessageMapper;
import com.jinxu.mes.mapper.UserMapper;
import com.jinxu.mes.tenant.TenantContext;
import com.jinxu.mes.vo.NotifyMessageVO;
import com.jinxu.mes.vo.NotifyUnreadVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 站内消息通知中心服务（投递 + 查询 + 已读/已办）。
 *
 * <p>投递入口与 {@code FlowLogService} 先例一致：由业务 Service 在同一事务内调用，
 * 业务失败时消息一并回滚，不会出现「单据没成功却收到了通知」。</p>
 *
 * <p><b>越权防护</b>：所有查询与写操作一律按 {@code receiver_id = 当前登录用户} 限定，
 * 前端传入的任何 receiverId 都被忽略。</p>
 *
 * @author jinxu
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotifyService {

    /** 管理员角色编码，对应 t_user.role_type */
    private static final String ADMIN_ROLE = "ADMIN";

    /** 用户启用状态 */
    private static final int USER_STATUS_ENABLED = 1;

    /** 未读数 Redis Key 前缀：notify:unread:{tenantId}:{userId} */
    private static final String UNREAD_KEY_PREFIX = "notify:unread:";

    /** 未读数 Redis Hash 中「总数」字段名 */
    private static final String UNREAD_TOTAL_FIELD = "total";

    /** 系统发送人名称 */
    private static final String SYSTEM_SENDER_NAME = "系统";

    /** 标题最大长度，对应 t_notify_message.title */
    private static final int TITLE_MAX_LEN = 128;

    /** 正文最大长度，对应 t_notify_message.content */
    private static final int CONTENT_MAX_LEN = 512;

    /** 单据编号最大长度，对应 t_notify_message.biz_no */
    private static final int BIZ_NO_MAX_LEN = 64;

    /** 路由最大长度，对应 t_notify_message.route */
    private static final int ROUTE_MAX_LEN = 128;

    /** 去重键最大长度，对应 t_notify_message.dedup_key */
    private static final int DEDUP_KEY_MAX_LEN = 160;

    /** 公告去重键前缀（每次发布用随机后缀，保证公告可重复发布） */
    private static final String ANNOUNCE_DEDUP_PREFIX = "SYSTEM:ANNOUNCE:";

    private final NotifyMessageMapper notifyMessageMapper;
    private final NotifyInboxMapper notifyInboxMapper;
    private final UserMapper userMapper;
    private final StringRedisTemplate redis;
    private final NotifyProperties notifyProperties;
    private final NotifyAssembler notifyAssembler;

    // ==================== 投递 ====================

    /**
     * 精确投递给单个收件人。
     *
     * @param receiverId 收件人ID
     * @param cmd        投递命令
     */
    public void sendToUser(Long receiverId, NotifySendCmd cmd) {
        if (receiverId == null) {
            return;
        }
        sendToUsers(List.of(receiverId), cmd);
    }

    /**
     * 按角色广播投递（按 t_user.role_type 查出收件人后展开为多人）。
     *
     * <p>查不到收件人时静默跳过并打 warn 日志——广播无人接收不应影响业务主流程。</p>
     *
     * @param roleType 角色编码（如 ENGINEER）
     * @param cmd      投递命令
     */
    public void sendToRole(String roleType, NotifySendCmd cmd) {
        if (!notifyProperties.isEnabled()) {
            return;
        }
        if (roleType == null || roleType.isBlank()) {
            log.warn("[Notify] sendToRole 角色编码为空，已跳过投递");
            return;
        }
        Long tenantId = TenantContext.getTenantIdOrNull();
        if (tenantId == null) {
            log.warn("[Notify] sendToRole 缺少租户上下文，已跳过投递: roleType={}", roleType);
            return;
        }
        List<Long> receiverIds = queryUserIds(tenantId, roleType);
        if (receiverIds.isEmpty()) {
            log.warn("[Notify] 角色 {} 下无可用收件人，已跳过投递: {}", roleType, cmd == null ? null : cmd.getTitle());
            return;
        }
        if (cmd != null) {
            // 记录命中角色，便于收件箱排查「这条消息发给谁了」
            cmd.setReceiverRole(roleType);
        }
        sendToUsers(receiverIds, cmd);
    }

    /**
     * 投递给多个收件人。
     *
     * <p>消息主体按 dedup_key 去重落库（一次），再按人展开写收件箱；只有真正新增的收件
     * 才递增未读数，避免重复投递把角标算高。</p>
     *
     * @param receiverIds 收件人ID集合
     * @param cmd         投递命令
     */
    @Transactional
    public void sendToUsers(Collection<Long> receiverIds, NotifySendCmd cmd) {
        if (!notifyProperties.isEnabled()) {
            // 总开关关闭时静默跳过，不抛异常、不打 error
            return;
        }
        if (receiverIds == null || receiverIds.isEmpty()) {
            return;
        }
        if (cmd == null || cmd.getCategory() == null || cmd.getLevel() == null
                || isBlank(cmd.getTitle()) || isBlank(cmd.getDedupKey())) {
            log.warn("[Notify] 投递命令缺少必填项（category/level/title/dedupKey），已跳过");
            return;
        }
        Long tenantId = TenantContext.getTenantIdOrNull();
        if (tenantId == null) {
            // 定时任务场景需显式设置租户上下文，一期尚未接入扫描任务
            log.warn("[Notify] 缺少租户上下文，已跳过投递: {}", cmd.getTitle());
            return;
        }

        NotifyMessageDO message = buildMessage(tenantId, cmd);
        if (cmd.isMergeOnConflict()) {
            notifyMessageMapper.upsertMerge(message);
        } else {
            notifyMessageMapper.insertIgnore(message);
        }
        Long messageId = notifyMessageMapper.selectIdByDedupKey(tenantId, message.getDedupKey());
        if (messageId == null) {
            log.warn("[Notify] 消息落库后回查失败，已跳过收件展开: dedupKey={}", message.getDedupKey());
            return;
        }

        String handleStatus = cmd.getHandleStatus() == null
                ? NotifyHandleStatusEnum.NONE.getCode()
                : cmd.getHandleStatus().getCode();
        boolean countInBadge = countInBadge(cmd.getCategory());

        // 先只收集本次真正新增（未被 dedup 去重）的收件人未读增量，Redis 写入延后到事务提交后
        List<UnreadDelta> deltas = new ArrayList<>();
        for (Long receiverId : distinct(receiverIds)) {
            NotifyInboxDO inbox = new NotifyInboxDO();
            inbox.setTenantId(tenantId);
            inbox.setMessageId(messageId);
            inbox.setReceiverId(receiverId);
            inbox.setReceiverRole(cmd.getReceiverRole());
            inbox.setCategory(cmd.getCategory().getCode());
            inbox.setLevel(cmd.getLevel().getCode());
            inbox.setReadFlag(false);
            inbox.setHandleStatus(handleStatus);
            int inserted = notifyInboxMapper.insertIgnore(inbox);
            if (inserted > 0) {
                deltas.add(new UnreadDelta(tenantId, receiverId, 1L));
            }
        }
        // 未读数写 Redis 从事务内移出，改为提交后执行：
        // 1) Redis 无法随 DB 事务回滚，若在事务内自增，外层业务回滚后角标会永久虚高且无补偿；
        // 2) Redis 抖动/超时若在事务内抛出，会把业务主事务一起拖回滚，单点故障被放大成业务故障。
        NotifyCategoryEnum category = cmd.getCategory();
        runAfterCommit(() -> incrementUnreadBatch(category, countInBadge, deltas));
    }

    /**
     * 关闭指定消息的全部待办（单据已处理后调用）。
     *
     * <p>把对应收件箱行逻辑删除，并把其中尚未读的行从 Redis 未读数中精确递减，
     * 保证「单据办完 → 待办自动消失且角标同步减少」。</p>
     *
     * @param dedupKey 投递时使用的去重键
     */
    @Transactional
    public void revoke(String dedupKey) {
        if (!notifyProperties.isEnabled() || isBlank(dedupKey)) {
            return;
        }
        Long tenantId = TenantContext.getTenantIdOrNull();
        if (tenantId == null) {
            log.warn("[Notify] revoke 缺少租户上下文，已跳过: dedupKey={}", dedupKey);
            return;
        }
        Long messageId = notifyMessageMapper.selectIdByDedupKey(tenantId, truncate(dedupKey, DEDUP_KEY_MAX_LEN));
        if (messageId == null) {
            log.warn("[Notify] revoke 未找到对应消息，可能已关闭或已归档: dedupKey={}", dedupKey);
            return;
        }

        QueryWrapper<NotifyInboxDO> wrapper = new QueryWrapper<>();
        wrapper.eq("tenant_id", tenantId).eq("message_id", messageId);
        // 先取出尚未读的行，用于精确递减 Redis；再整体逻辑删除
        List<NotifyInboxDO> rows = notifyInboxMapper.selectList(wrapper);
        notifyInboxMapper.delete(wrapper);
        for (NotifyInboxDO row : rows) {
            if (!Boolean.TRUE.equals(row.getReadFlag())) {
                NotifyCategoryEnum category = NotifyCategoryEnum.of(row.getCategory());
                if (category != null) {
                    decrementUnread(tenantId, row.getReceiverId(), category, 1L, countInBadge(category));
                }
            }
        }
    }

    /**
     * 发布系统公告（仅管理员）。
     *
     * @param dto 公告入参；receiverRole 为空表示全员
     * @return 实际投递的收件人数
     */
    @Transactional
    public int publish(NotifyPublishDTO dto) {
        requireAdmin();
        Long tenantId = TenantContext.getTenantId();
        NotifyLevelEnum level = NotifyLevelEnum.of(dto.getLevel());
        if (level == null) {
            level = NotifyLevelEnum.P2;
        }
        List<Long> receiverIds = queryUserIds(tenantId, dto.getReceiverRole());
        if (receiverIds.isEmpty()) {
            log.warn("[Notify] 公告无可用收件人: title={}", dto.getTitle());
            return 0;
        }
        // 公告可重复发布，用随机后缀保证每次都是新消息（否则会被 dedup 去重吃掉）
        NotifySendCmd cmd = NotifySendCmd.builder()
                .category(NotifyCategoryEnum.SYSTEM)
                .level(level)
                .title(dto.getTitle())
                .content(dto.getContent())
                .bizType(NotifyBizTypeEnum.SYSTEM.getCode())
                .dedupKey(ANNOUNCE_DEDUP_PREFIX + UUID.randomUUID().toString().replace("-", ""))
                .handleStatus(NotifyHandleStatusEnum.NONE)
                .build();
        sendToUsers(receiverIds, cmd);
        return receiverIds.size();
    }

    // ==================== 查询与已读 ====================

    /**
     * 分页查询当前用户的消息（category/status/keyword 均可为空）。
     *
     * @param page     页码
     * @param pageSize 每页条数
     * @param category 分类编码（可空）
     * @param status   UNREAD/READ（可空=全部）
     * @param keyword  标题/内容/单据号模糊关键字（可空）
     * @return 分页结果（禁止向外暴露 IPage）
     */
    public PageResult<NotifyMessageVO> page(long page, long pageSize, String category, String status, String keyword) {
        Long tenantId = TenantContext.getTenantId();
        Long receiverId = StpUtil.getLoginIdAsLong();
        boolean unreadOnly = "UNREAD".equalsIgnoreCase(status);
        boolean readOnly = "READ".equalsIgnoreCase(status);
        String keywordLike = isBlank(keyword) ? null : "%" + keyword.trim() + "%";
        Page<NotifyMessageVO> result = notifyInboxMapper.selectPageVO(
                Page.of(page, pageSize), tenantId, receiverId, emptyToNull(category),
                unreadOnly, readOnly, keywordLike);
        for (NotifyMessageVO vo : result.getRecords()) {
            if (vo.getReadFlag() == null) {
                vo.setReadFlag(Boolean.FALSE);
            }
        }
        return PageResult.of(result.getRecords(), result.getTotal(), page, pageSize);
    }

    /**
     * 消息详情（正文为全文）。
     *
     * @param inboxId 收件箱ID
     * @return 视图对象
     */
    public NotifyMessageVO detail(Long inboxId) {
        Long tenantId = TenantContext.getTenantId();
        Long receiverId = StpUtil.getLoginIdAsLong();
        NotifyInboxDO inbox = requireOwnInbox(inboxId, tenantId, receiverId);
        NotifyMessageDO message = notifyMessageMapper.selectById(inbox.getMessageId());
        if (message == null) {
            throw new NotFoundException(ErrorMsg.NOTIFY_MESSAGE_NOT_FOUND);
        }
        return notifyAssembler.toVO(inbox, message);
    }

    /**
     * 查询当前用户未读数（只读 Redis，key 丢失时回源 DB 并以 HSETNX 防并发踩踏）。
     *
     * @return 未读统计
     */
    public NotifyUnreadVO unreadCount() {
        Long tenantId = TenantContext.getTenantId();
        Long receiverId = StpUtil.getLoginIdAsLong();
        String key = unreadKey(tenantId, receiverId);
        if (!Boolean.TRUE.equals(redis.hasKey(key))) {
            warmUpUnread(key, tenantId, receiverId);
        }
        Map<Object, Object> entries = redis.opsForHash().entries(key);

        Map<String, Long> byCategory = new LinkedHashMap<>();
        for (NotifyCategoryEnum category : NotifyCategoryEnum.values()) {
            byCategory.put(category.getCode(), parseLong(entries.get(category.getCode())));
        }
        NotifyUnreadVO vo = new NotifyUnreadVO();
        vo.setByCategory(byCategory);
        vo.setTotal(parseLong(entries.get(UNREAD_TOTAL_FIELD)));
        return vo;
    }

    /**
     * 单条置为已读（幂等）。
     *
     * @param inboxId 收件箱ID
     */
    @Transactional
    public void read(Long inboxId) {
        Long tenantId = TenantContext.getTenantId();
        Long receiverId = StpUtil.getLoginIdAsLong();
        NotifyInboxDO inbox = requireOwnInbox(inboxId, tenantId, receiverId);
        if (Boolean.TRUE.equals(inbox.getReadFlag())) {
            return;
        }
        markRead(inboxId, LocalDateTime.now());
        NotifyCategoryEnum category = NotifyCategoryEnum.of(inbox.getCategory());
        if (category != null) {
            decrementUnread(tenantId, receiverId, category, 1L, countInBadge(category));
        }
    }

    /**
     * 全部置为已读（可按分类限定）。
     *
     * <p>Redis 侧必须按真实条数递减，不能直接清零——否则剩余未读会被算错。</p>
     *
     * @param category 分类编码（可空=全部）
     * @return 本次置为已读的条数
     */
    @Transactional
    public int readAll(String category) {
        Long tenantId = TenantContext.getTenantId();
        Long receiverId = StpUtil.getLoginIdAsLong();
        String categoryCode = emptyToNull(category);
        // 先取真实未读分布，用于精确递减
        Map<String, Long> unread = unreadByCategory(tenantId, receiverId);
        int updated = notifyInboxMapper.markAllRead(tenantId, receiverId, categoryCode);
        for (Map.Entry<String, Long> entry : unread.entrySet()) {
            if (categoryCode != null && !categoryCode.equals(entry.getKey())) {
                continue;
            }
            NotifyCategoryEnum cat = NotifyCategoryEnum.of(entry.getKey());
            if (cat != null) {
                decrementUnread(tenantId, receiverId, cat, entry.getValue(), countInBadge(cat));
            }
        }
        return updated;
    }

    /**
     * 待办「去处理」：置已读 + handle_status=HANDLED + 记录处理时间。
     *
     * @param inboxId 收件箱ID
     */
    @Transactional
    public void handle(Long inboxId) {
        Long tenantId = TenantContext.getTenantId();
        Long receiverId = StpUtil.getLoginIdAsLong();
        NotifyInboxDO inbox = requireOwnInbox(inboxId, tenantId, receiverId);
        boolean wasUnread = !Boolean.TRUE.equals(inbox.getReadFlag());

        NotifyInboxDO update = new NotifyInboxDO();
        update.setId(inboxId);
        update.setReadFlag(true);
        update.setReadTime(inbox.getReadTime() != null ? inbox.getReadTime() : LocalDateTime.now());
        update.setHandleStatus(NotifyHandleStatusEnum.HANDLED.getCode());
        update.setHandleTime(LocalDateTime.now());
        notifyInboxMapper.updateById(update);

        if (wasUnread) {
            NotifyCategoryEnum category = NotifyCategoryEnum.of(inbox.getCategory());
            if (category != null) {
                decrementUnread(tenantId, receiverId, category, 1L, countInBadge(category));
            }
        }
    }

    // ==================== 私有：Redis 未读数 ====================

    /** 待写入 Redis 的一笔未读增量：{@code (tenantId, userId, count)}，一次投递命中的每个收件人 +count */
    private record UnreadDelta(Long tenantId, Long userId, long count) {
    }

    /**
     * 提交后执行 Redis 副作用：当前存在事务时注册 afterCommit 回调，无事务时立即执行。
     *
     * <p>之所以要放到事务提交后，是因为 Redis 无法随 DB 事务一起回滚：在事务内写会让
     * 「业务回滚但角标已加」的脏数据永久残留；同时 Redis 抖动也不该把业务主事务拖回滚。
     * 回调体内部已自行吞掉异常，此处不再向外抛。</p>
     */
    private void runAfterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }

    /** 未读数 Redis Key */
    private String unreadKey(Long tenantId, Long userId) {
        return UNREAD_KEY_PREFIX + tenantId + ":" + userId;
    }

    /**
     * 提交后批量累加 Redis 未读数。
     *
     * <p>Redis 失败不影响业务主流程，未读数以 DB 为准、可由 DB 重建，故仅打 warn 不上抛。</p>
     */
    private void incrementUnreadBatch(NotifyCategoryEnum category, boolean countInBadge, List<UnreadDelta> deltas) {
        if (deltas == null || deltas.isEmpty()) {
            return;
        }
        try {
            for (UnreadDelta delta : deltas) {
                incrementUnread(delta.tenantId(), delta.userId(), category, delta.count(), countInBadge);
            }
        } catch (Exception e) {
            // Redis 失败不影响业务，未读数以 DB 为准可重建
            log.warn("[Notify] 提交后累加 Redis 未读数失败，已忽略: {}", e.getMessage());
        }
    }

    /**
     * 投递未读消息时递增：分类字段恒增（保证 byCategory 准确），
     * total 仅在「计入角标」时递增（BUSINESS 默认不计入）。
     */
    private void incrementUnread(Long tenantId, Long userId, NotifyCategoryEnum category, long delta, boolean countInBadge) {
        if (delta <= 0) {
            return;
        }
        String key = unreadKey(tenantId, userId);
        redis.opsForHash().increment(key, category.getCode(), delta);
        if (countInBadge) {
            redis.opsForHash().increment(key, UNREAD_TOTAL_FIELD, delta);
        }
    }

    /**
     * 置已读时按真实条数递减；字段值 ≤0 时删除字段作为兜底。
     *
     * <p>key 不存在说明未读数为冷数据，DB 才是真相，直接跳过以免写入负数。</p>
     */
    private void decrementUnread(Long tenantId, Long userId, NotifyCategoryEnum category, long delta, boolean countInBadge) {
        if (delta <= 0) {
            return;
        }
        String key = unreadKey(tenantId, userId);
        if (!Boolean.TRUE.equals(redis.hasKey(key))) {
            return;
        }
        Long categoryValue = redis.opsForHash().increment(key, category.getCode(), -delta);
        if (categoryValue != null && categoryValue <= 0) {
            redis.opsForHash().delete(key, category.getCode());
        }
        if (countInBadge) {
            Long totalValue = redis.opsForHash().increment(key, UNREAD_TOTAL_FIELD, -delta);
            if (totalValue != null && totalValue <= 0) {
                redis.opsForHash().delete(key, UNREAD_TOTAL_FIELD);
            }
        }
    }

    /**
     * 冷启动 / key 丢失时回源 DB 统计，用 HSETNX（putIfAbsent）防止并发踩踏覆盖。
     *
     * <p>与投递一致，Redis 写入放到事务提交后：回源统计若发生在未提交事务内，
     * 直接写 Redis 会把未提交数据缓存下来，且 Redis 无法随事务回滚。</p>
     */
    private void warmUpUnread(String key, Long tenantId, Long userId) {
        Map<String, Long> counts = unreadByCategory(tenantId, userId);
        long badgeTotal = 0L;
        for (Map.Entry<String, Long> entry : counts.entrySet()) {
            NotifyCategoryEnum category = NotifyCategoryEnum.of(entry.getKey());
            if (category != null && countInBadge(category)) {
                badgeTotal += entry.getValue();
            }
        }
        long finalBadgeTotal = badgeTotal;
        runAfterCommit(() -> writeUnreadCache(key, counts, finalBadgeTotal));
    }

    /**
     * 回源写入 Redis 未读缓存；Redis 失败不影响业务，未读数以 DB 为准可重建，故仅打 warn 不上抛。
     */
    private void writeUnreadCache(String key, Map<String, Long> counts, long badgeTotal) {
        try {
            for (Map.Entry<String, Long> entry : counts.entrySet()) {
                redis.opsForHash().putIfAbsent(key, entry.getKey(), String.valueOf(entry.getValue()));
            }
            redis.opsForHash().putIfAbsent(key, UNREAD_TOTAL_FIELD, String.valueOf(badgeTotal));
        } catch (Exception e) {
            // Redis 失败不影响业务，未读数以 DB 为准可重建
            log.warn("[Notify] 回源写入 Redis 未读数失败，已忽略: {}", e.getMessage());
        }
    }

    /** 从 DB 统计当前用户各分类未读数 */
    private Map<String, Long> unreadByCategory(Long tenantId, Long userId) {
        Map<String, Long> counts = new LinkedHashMap<>();
        for (Map<String, Object> row : notifyInboxMapper.countUnreadByCategory(tenantId, userId)) {
            Object category = row.get("category");
            if (category == null) {
                continue;
            }
            counts.put(category.toString(), parseLong(row.get("cnt")));
        }
        return counts;
    }

    // ==================== 私有：通用 ====================

    /** 组装消息主体（截断超长文本，避免写入失败影响主业务） */
    private NotifyMessageDO buildMessage(Long tenantId, NotifySendCmd cmd) {
        NotifyMessageDO message = new NotifyMessageDO();
        message.setTenantId(tenantId);
        message.setCategory(cmd.getCategory().getCode());
        message.setLevel(cmd.getLevel().getCode());
        message.setTitle(truncate(cmd.getTitle(), TITLE_MAX_LEN));
        message.setContent(truncate(cmd.getContent(), CONTENT_MAX_LEN));
        message.setBizType(cmd.getBizType());
        message.setBizId(cmd.getBizId());
        message.setBizNo(truncate(cmd.getBizNo(), BIZ_NO_MAX_LEN));
        message.setRoute(withBizNoCondition(cmd.getRoute(), cmd.getBizNo()));
        message.setDedupKey(truncate(cmd.getDedupKey(), DEDUP_KEY_MAX_LEN));
        fillSender(message);
        return message;
    }

    /** 填充发送人；系统自动产生（或查不到用户）时记为「系统」 */
    private void fillSender(NotifyMessageDO message) {
        Long senderId = currentUserId();
        if (senderId == null) {
            message.setSenderId(null);
            message.setSenderName(SYSTEM_SENDER_NAME);
            return;
        }
        message.setSenderId(senderId);
        UserDO user = userMapper.selectById(senderId);
        if (user == null) {
            message.setSenderName(SYSTEM_SENDER_NAME);
        } else if (user.getRealName() != null && !user.getRealName().isEmpty()) {
            message.setSenderName(user.getRealName());
        } else {
            message.setSenderName(user.getUsername());
        }
    }

    /** 校验当前用户为管理员 */
    private void requireAdmin() {
        Long userId = currentUserId();
        if (userId == null) {
            throw new BizException(ErrorMsg.UNAUTHORIZED);
        }
        UserDO user = userMapper.selectById(userId);
        if (user == null || !ADMIN_ROLE.equals(user.getRoleType())) {
            throw new BizException(ErrorMsg.FORBIDDEN);
        }
    }

    /** 加载并校验收件箱行归属「当前用户 + 当前租户」 */
    private NotifyInboxDO requireOwnInbox(Long inboxId, Long tenantId, Long receiverId) {
        NotifyInboxDO inbox = notifyInboxMapper.selectById(inboxId);
        if (inbox == null || !tenantId.equals(inbox.getTenantId()) || !receiverId.equals(inbox.getReceiverId())) {
            throw new NotFoundException(ErrorMsg.NOTIFY_MESSAGE_NOT_FOUND);
        }
        return inbox;
    }

    /** 标记单条已读 */
    private void markRead(Long inboxId, LocalDateTime readTime) {
        NotifyInboxDO update = new NotifyInboxDO();
        update.setId(inboxId);
        update.setReadFlag(true);
        update.setReadTime(readTime);
        notifyInboxMapper.updateById(update);
    }

    /**
     * 查租户内启用用户ID（roleType 为空=全部启用用户）。
     * 只 select id，避免无谓列传输。
     */
    private List<Long> queryUserIds(Long tenantId, String roleType) {
        QueryWrapper<UserDO> wrapper = new QueryWrapper<>();
        wrapper.select("id").eq("tenant_id", tenantId).eq("status", USER_STATUS_ENABLED);
        if (!isBlank(roleType)) {
            wrapper.eq("role_type", roleType);
        }
        return userMapper.selectList(wrapper).stream().map(UserDO::getId).toList();
    }

    /** 分类是否计入铃铛角标 */
    private boolean countInBadge(NotifyCategoryEnum category) {
        if (category == null) {
            return false;
        }
        if (category == NotifyCategoryEnum.BUSINESS) {
            return notifyProperties.isBusinessCountInBadge();
        }
        return category.isCanCountUnread();
    }

    /** 收件人去重且保持顺序 */
    private static Set<Long> distinct(Collection<Long> receiverIds) {
        Set<Long> ids = new LinkedHashSet<>();
        for (Long id : receiverIds) {
            if (id != null) {
                ids.add(id);
            }
        }
        return ids;
    }

    /** 取当前登录用户ID；未登录返回 null */
    private Long currentUserId() {
        try {
            return StpUtil.getLoginIdAsLong();
        } catch (Exception e) {
            return null;
        }
    }

    /** 空白串统一转 null，避免 SQL 里出现 category = '' */
    private static String emptyToNull(String value) {
        return isBlank(value) ? null : value.trim();
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    /** 超长截断，防止通知写入失败影响业务主流程 */
    private static String truncate(String text, int maxLen) {
        if (text == null || text.length() <= maxLen) {
            return text;
        }
        return text.substring(0, maxLen);
    }

    /**
     * 给跳转路由拼上单据条件：形如 {@code /inventory/stock?keyword=MT-SCREW-6M}。
     *
     * <p>通知只说「物料 MT-SCREW-6M 库存低于安全库存」，只跳到模块页面用户还得自己去找，
     * 因此把单据编号作为 {@code keyword} 查询参数带上，落地页可直接过滤到该单据
     * （各列表页筛选框字段统一为 keyword，与通知路由约定一致）。</p>
     *
     * <p>无单据编号（如系统公告）或路由已自带查询串时不改动，原样返回。</p>
     *
     * @param route 业务页面路由
     * @param bizNo 单据编号（订单号 / 质检单号 / 物料编码等）
     * @return 带条件的路由
     */
    private static String withBizNoCondition(String route, String bizNo) {
        if (route == null || route.isBlank() || bizNo == null || bizNo.isBlank() || route.contains("?")) {
            return truncate(route, ROUTE_MAX_LEN);
        }
        String withQuery = route + "?keyword=" + URLEncoder.encode(bizNo, StandardCharsets.UTF_8);
        return truncate(withQuery, ROUTE_MAX_LEN);
    }

    /** Redis 取出的值（String）转 long，异常兜底 0 */
    private static long parseLong(Object value) {
        if (value == null) {
            return 0L;
        }
        try {
            return Long.parseLong(value.toString());
        } catch (NumberFormatException e) {
            return 0L;
        }
    }
}
