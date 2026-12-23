package com.jinxu.mes.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.jinxu.mes.entity.NotifyMessageDO;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 站内消息主体 Mapper（无 XML）。
 *
 * <p>去重落库走 PostgreSQL 部分唯一索引 {@code uk_notify_message_dedup}
 * （tenant_id, dedup_key）WHERE is_deleted = FALSE，因此 ON CONFLICT 必须带上同样的
 * 索引谓词 {@code WHERE is_deleted = FALSE} 才能命中该索引；若只写 (tenant_id, dedup_key)
 * 会因「无匹配唯一索引」报错。</p>
 */
@Mapper
public interface NotifyMessageMapper extends BaseMapper<NotifyMessageDO> {

    /**
     * 去重投递：同一 dedup_key 已存在（未删除）时静默忽略，当天不重复打扰。
     *
     * @param message 消息主体（tenant_id / dedup_key 必填）
     * @return 实际写入行数（1=新消息；0=命中去重）
     */
    @Insert("INSERT INTO t_notify_message "
            + "(tenant_id, category, level, title, content, biz_type, biz_id, biz_no, route, "
            + "sender_id, sender_name, dedup_key) "
            + "VALUES (#{tenantId}, #{category}, #{level}, #{title}, #{content}, #{bizType}, #{bizId}, #{bizNo}, "
            + "#{route}, #{senderId}, #{senderName}, #{dedupKey}) "
            + "ON CONFLICT (tenant_id, dedup_key) WHERE is_deleted = FALSE DO NOTHING")
    int insertIgnore(NotifyMessageDO message);

    /**
     * 合并刷新：同一 dedup_key 已存在时刷新标题/正文/级别/路由与更新时间，用于
     * 「同一工单反复超期扫描」这类需要内容递进的场景（内容由调用方拼好传入）。
     *
     * @param message 消息主体（tenant_id / dedup_key 必填）
     * @return 实际写入行数（1=新建或刷新；0=理论上不出现）
     */
    @Insert("INSERT INTO t_notify_message "
            + "(tenant_id, category, level, title, content, biz_type, biz_id, biz_no, route, "
            + "sender_id, sender_name, dedup_key) "
            + "VALUES (#{tenantId}, #{category}, #{level}, #{title}, #{content}, #{bizType}, #{bizId}, #{bizNo}, "
            + "#{route}, #{senderId}, #{senderName}, #{dedupKey}) "
            + "ON CONFLICT (tenant_id, dedup_key) WHERE is_deleted = FALSE "
            + "DO UPDATE SET title = EXCLUDED.title, content = EXCLUDED.content, level = EXCLUDED.level, "
            + "route = EXCLUDED.route, updated_at = now()")
    int upsertMerge(NotifyMessageDO message);

    /**
     * 按去重键取消息ID（落库后回查，避免依赖 ON CONFLICT 场景下不可靠的自增回填）。
     *
     * @param tenantId 租户ID
     * @param dedupKey 去重键
     * @return 消息ID；不存在返回 {@code null}
     */
    @Select("SELECT id FROM t_notify_message "
            + "WHERE tenant_id = #{tenantId} AND dedup_key = #{dedupKey} AND is_deleted = FALSE")
    Long selectIdByDedupKey(@Param("tenantId") Long tenantId, @Param("dedupKey") String dedupKey);
}
