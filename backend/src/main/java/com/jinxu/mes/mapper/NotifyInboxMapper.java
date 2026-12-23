package com.jinxu.mes.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jinxu.mes.entity.NotifyInboxDO;
import com.jinxu.mes.vo.NotifyMessageVO;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 站内消息收件箱 Mapper（无 XML）。
 *
 * <p>列表查询用 JOIN 一次性取回消息主体字段，正文按 {@code LEFT(content, 60)} 截断，
 * 严禁 {@code SELECT *}；未读数回源仅做 {@code SELECT category, count(1)} 分组统计。</p>
 */
@Mapper
public interface NotifyInboxMapper extends BaseMapper<NotifyInboxDO> {

    /**
     * 写入收件箱一行；同一 (tenant_id, receiver_id, message_id) 已存在（未删除）时静默忽略，
     * 使「同一消息重复投递给同一人」天然幂等，返回值供调用方判断是否需要递增未读数。
     *
     * @param inbox 收件箱记录（tenant_id / message_id / receiver_id 必填）
     * @return 实际写入行数（1=新收件；0=已存在）
     */
    @Insert("INSERT INTO t_notify_inbox "
            + "(tenant_id, message_id, receiver_id, receiver_role, category, level, read_flag, handle_status) "
            + "VALUES (#{tenantId}, #{messageId}, #{receiverId}, #{receiverRole}, #{category}, #{level}, FALSE, #{handleStatus}) "
            + "ON CONFLICT (tenant_id, receiver_id, message_id) WHERE is_deleted = FALSE DO NOTHING")
    int insertIgnore(NotifyInboxDO inbox);

    /**
     * 分页查询「我的消息」（JOIN 消息主体，含未读/已读与分类过滤、关键字模糊匹配）。
     *
     * <p>排序按设计口径：分类权重 → 级别权重 → 时间倒序；keywordLike 由 Service 侧预先
     * 拼成 {@code %kw%}，避免 pgjdbc 在 stringtype=unspecified 下无法推断参数类型。</p>
     *
     * @param page        MyBatis-Plus 分页对象
     * @param tenantId    租户ID
     * @param receiverId  收件人ID（当前登录用户）
     * @param category    分类编码（可空）
     * @param unreadOnly  仅未读（true 时生效）
     * @param readOnly    仅已读（true 时生效）
     * @param keywordLike 关键字模糊串（可空）
     * @return 分页视图对象
     */
    @Select("<script>"
            + "SELECT i.id AS id, i.category AS category, i.level AS level, m.title AS title, "
            + "LEFT(m.content, 60) AS content, m.biz_type AS biz_type, m.biz_no AS biz_no, m.route AS route, "
            + "m.sender_name AS sender_name, i.read_flag AS read_flag, i.read_time AS read_time, "
            + "i.created_at AS create_time, i.handle_status AS handle_status "
            + "FROM t_notify_inbox i JOIN t_notify_message m ON m.id = i.message_id "
            + "WHERE i.tenant_id = #{tenantId} AND i.receiver_id = #{receiverId} "
            + "AND i.is_deleted = FALSE AND m.is_deleted = FALSE "
            + "<if test='category != null and category != \"\"'> AND i.category = #{category}</if>"
            + "<if test='unreadOnly'> AND i.read_flag = FALSE</if>"
            + "<if test='readOnly'> AND i.read_flag = TRUE</if>"
            + "<if test='keywordLike != null and keywordLike != \"\"'> "
            + "AND (m.title LIKE #{keywordLike} OR m.content LIKE #{keywordLike} OR m.biz_no LIKE #{keywordLike})</if> "
            + "ORDER BY CASE i.category WHEN 'TODO' THEN 1 WHEN 'ALERT' THEN 2 WHEN 'BUSINESS' THEN 3 ELSE 4 END, "
            + "CASE i.level WHEN 'P0' THEN 1 WHEN 'P1' THEN 2 ELSE 3 END, "
            + "i.created_at DESC, i.id DESC"
            + "</script>")
    Page<NotifyMessageVO> selectPageVO(Page<NotifyMessageVO> page,
                                       @Param("tenantId") Long tenantId,
                                       @Param("receiverId") Long receiverId,
                                       @Param("category") String category,
                                       @Param("unreadOnly") boolean unreadOnly,
                                       @Param("readOnly") boolean readOnly,
                                       @Param("keywordLike") String keywordLike);

    /**
     * 按分类统计指定收件人的未读条数（Redis 冷启动 / key 丢失时回源；也用于全部已读后精确递减）。
     *
     * @param tenantId   租户ID
     * @param receiverId 收件人ID
     * @return 每行含 category 与 cnt 两列
     */
    @Select("SELECT category AS category, count(1) AS cnt FROM t_notify_inbox "
            + "WHERE tenant_id = #{tenantId} AND receiver_id = #{receiverId} "
            + "AND read_flag = FALSE AND is_deleted = FALSE GROUP BY category")
    List<Map<String, Object>> countUnreadByCategory(@Param("tenantId") Long tenantId,
                                                    @Param("receiverId") Long receiverId);

    /**
     * 批量置为已读（可按分类限定），返回本次更新的真实条数。
     *
     * @param tenantId   租户ID
     * @param receiverId 收件人ID
     * @param category   分类编码（可空=全部）
     * @return 实际更新条数
     */
    @Update("<script>"
            + "UPDATE t_notify_inbox SET read_flag = TRUE, read_time = now(), updated_at = now() "
            + "WHERE tenant_id = #{tenantId} AND receiver_id = #{receiverId} "
            + "AND read_flag = FALSE AND is_deleted = FALSE "
            + "<if test='category != null and category != \"\"'> AND category = #{category}</if>"
            + "</script>")
    int markAllRead(@Param("tenantId") Long tenantId,
                    @Param("receiverId") Long receiverId,
                    @Param("category") String category);

    /**
     * 归档：将「已读且创建时间早于 cutoff」的收件箱行逻辑删除（跨租户，系统任务）。
     *
     * <p>该操作由定时任务触发，无租户上下文，且本就<b>刻意跨租户</b>执行，
     * 故显式豁免多租户插件，避免 SQL 构建阶段因缺少租户上下文而失败。</p>
     *
     * @param cutoff 归档时间水位（now - keepReadDays）
     * @return 实际归档条数
     */
    @InterceptorIgnore(tenantLine = "true")
    @Update("UPDATE t_notify_inbox SET is_deleted = TRUE, updated_at = now() "
            + "WHERE read_flag = TRUE AND is_deleted = FALSE AND created_at < #{cutoff}")
    int archiveReadBefore(@Param("cutoff") LocalDateTime cutoff);
}
