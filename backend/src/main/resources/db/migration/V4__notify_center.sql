-- ============================================================================
-- V4__notify_center.sql
-- 目标：落地「站内消息通知中心」两张核心表（发件箱 + 收件箱分离）
--
-- ⚠️ 执行须知（人工确认后执行，本项目未启用 Flyway 自动迁移）：
--   1. 本脚本为手工迁移脚本，不会随应用启动自动执行。
--   2. 务必先在【测试库】完整验证通过后，再在生产库执行。
--   3. 执行前【必须备份】相关数据库（例如 pg_dump），以便回滚。
--   4. 建议在业务低峰期执行；本脚本仅新建表与索引，不修改既有表。
--   5. 两张表通过 code 冗余（category/level）换取单表过滤能力，索引命名/结构与本脚本
--      保持一致，避免重复约束。
--
-- 设计要点（详见 docs/金序MES-消息通知中心-后端设计方案.md 第二章、第三章）：
--   - 消息内容只存一份（t_notify_message），多人接收复用，避免内容冗余与阅读列表膨胀；
--   - 已读/已办状态按人隔离（t_notify_inbox），category/level 冗余以便走单表覆盖索引；
--   - 去重依赖 (tenant_id, dedup_key) 的【部分唯一索引】(WHERE is_deleted = FALSE)，
--     应用侧用 INSERT ... ON CONFLICT (tenant_id, dedup_key) WHERE is_deleted = FALSE 命中它。
-- ============================================================================


-- ----------------------------------------------------------------------------
-- 一、消息主体表（发件箱）
-- ----------------------------------------------------------------------------
CREATE TABLE t_notify_message (
    id           BIGSERIAL    PRIMARY KEY,
    tenant_id    BIGINT       NOT NULL,
    category     VARCHAR(16)  NOT NULL,
    level        VARCHAR(8)   NOT NULL DEFAULT 'P2',
    title        VARCHAR(128) NOT NULL,
    content      VARCHAR(512),
    biz_type     VARCHAR(32),
    biz_id       BIGINT,
    biz_no       VARCHAR(64),
    route        VARCHAR(128),
    sender_id    BIGINT,
    sender_name  VARCHAR(64),
    dedup_key    VARCHAR(160) NOT NULL,
    created_at   TIMESTAMP    NOT NULL DEFAULT now(),
    updated_at   TIMESTAMP    NOT NULL DEFAULT now(),
    is_deleted   BOOLEAN      NOT NULL DEFAULT FALSE
);
COMMENT ON TABLE  t_notify_message            IS '站内消息主体表（发件箱，内容只存一份）';
COMMENT ON COLUMN t_notify_message.tenant_id  IS '租户ID';
COMMENT ON COLUMN t_notify_message.category   IS '分类：TODO待办/ALERT预警/BUSINESS业务动态/SYSTEM系统公告，取值见 NotifyCategoryEnum';
COMMENT ON COLUMN t_notify_message.level      IS '优先级：P0紧急/P1重要/P2普通，取值见 NotifyLevelEnum';
COMMENT ON COLUMN t_notify_message.title      IS '消息标题';
COMMENT ON COLUMN t_notify_message.content    IS '消息正文（列表页按 LEFT(content,60) 截断展示）';
COMMENT ON COLUMN t_notify_message.biz_type   IS '关联业务单据类型，取值见 NotifyBizTypeEnum';
COMMENT ON COLUMN t_notify_message.biz_id     IS '关联业务单据ID';
COMMENT ON COLUMN t_notify_message.biz_no     IS '关联业务单据编号快照';
COMMENT ON COLUMN t_notify_message.route      IS '前端跳转路由（绝对路径），为空表示无跳转';
COMMENT ON COLUMN t_notify_message.sender_id  IS '发送人ID；系统自动产生时为 NULL';
COMMENT ON COLUMN t_notify_message.sender_name IS '发送人姓名快照，系统消息为「系统」';
COMMENT ON COLUMN t_notify_message.dedup_key  IS '去重键：分类:事件码:业务对象:时间粒度';
COMMENT ON COLUMN t_notify_message.created_at IS '创建时间';
COMMENT ON COLUMN t_notify_message.updated_at IS '更新时间';
COMMENT ON COLUMN t_notify_message.is_deleted IS '逻辑删除：false=有效 true=已删除';
-- 去重唯一索引：仅对未删除行生效，保证同一事件在租户内不重复落库
CREATE UNIQUE INDEX uk_notify_message_dedup ON t_notify_message (tenant_id, dedup_key) WHERE is_deleted = FALSE;


-- ----------------------------------------------------------------------------
-- 二、收件箱表（每个收件人一行，已读/已办按人隔离）
-- ----------------------------------------------------------------------------
CREATE TABLE t_notify_inbox (
    id            BIGSERIAL   PRIMARY KEY,
    tenant_id     BIGINT      NOT NULL,
    message_id    BIGINT      NOT NULL,
    receiver_id   BIGINT      NOT NULL,
    receiver_role VARCHAR(16),
    category      VARCHAR(16) NOT NULL,
    level         VARCHAR(8)  NOT NULL DEFAULT 'P2',
    read_flag     BOOLEAN     NOT NULL DEFAULT FALSE,
    read_time     TIMESTAMP,
    handle_status VARCHAR(16) NOT NULL DEFAULT 'NONE',
    handle_time   TIMESTAMP,
    created_at    TIMESTAMP   NOT NULL DEFAULT now(),
    updated_at    TIMESTAMP   NOT NULL DEFAULT now(),
    is_deleted    BOOLEAN     NOT NULL DEFAULT FALSE
);
COMMENT ON TABLE  t_notify_inbox               IS '站内消息收件箱表';
COMMENT ON COLUMN t_notify_inbox.tenant_id     IS '租户ID';
COMMENT ON COLUMN t_notify_inbox.message_id    IS '消息主体ID，对应 t_notify_message.id';
COMMENT ON COLUMN t_notify_inbox.receiver_id   IS '收件人ID，对应 t_user.id';
COMMENT ON COLUMN t_notify_inbox.receiver_role IS '命中角色编码（按角色投递时写入，便于排查），精确到人时为空';
COMMENT ON COLUMN t_notify_inbox.category      IS '分类冗余自消息主体，用于单表索引过滤，避免联表';
COMMENT ON COLUMN t_notify_inbox.level         IS '优先级冗余自消息主体';
COMMENT ON COLUMN t_notify_inbox.read_flag     IS '是否已读：false=未读 true=已读';
COMMENT ON COLUMN t_notify_inbox.read_time     IS '已读时间';
COMMENT ON COLUMN t_notify_inbox.handle_status IS '处理状态：NONE无需处理/PENDING待处理/HANDLED已办';
COMMENT ON COLUMN t_notify_inbox.handle_time   IS '处理（已办）时间';
COMMENT ON COLUMN t_notify_inbox.created_at    IS '创建时间';
COMMENT ON COLUMN t_notify_inbox.updated_at    IS '更新时间';
COMMENT ON COLUMN t_notify_inbox.is_deleted    IS '逻辑删除：false=有效 true=已删除';
-- 同一消息对同一人只保留一行（未删除），保证重复投递幂等
CREATE UNIQUE INDEX uk_notify_inbox        ON t_notify_inbox (tenant_id, receiver_id, message_id) WHERE is_deleted = FALSE;
-- 「我的未读」角标与未读列表：按人 + 已读状态过滤
CREATE INDEX idx_notify_inbox_unread       ON t_notify_inbox (tenant_id, receiver_id, read_flag, created_at DESC);
-- 按分类过滤的列表/全部已读：按人 + 分类过滤
CREATE INDEX idx_notify_inbox_cate         ON t_notify_inbox (tenant_id, receiver_id, category, created_at DESC);
