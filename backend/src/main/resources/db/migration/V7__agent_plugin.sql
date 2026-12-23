-- ============================================================================
-- V7__agent_plugin.sql
-- 目标：落地「能力插件（Agent）」两张表，并登记前端能力控制台菜单。
--
-- ⚠️ 执行须知（人工确认后执行，本项目未启用 Flyway 自动迁移）：
--   1. 本脚本为手工迁移脚本，不会随应用启动自动执行。
--   2. 先在【测试库】验证通过，再在生产库执行；执行前【必须备份】数据库。
--   3. 脚本仅新建表/索引与登记菜单，不修改既有业务表数据。
--
-- 设计要点（详见 docs/金序MES-能力插件Agent架构设计文档.md）：
--   - t_agent_registry：能力实现的注册信息，运行时解析以内存注册中心为准，
--     本表用于管理端查看与审计；tenant_id=0 表示系统级/全局注册。
--   - t_agent_invocation_log：每次能力调用留痕（追踪/耗时/状态/成本）。
-- ============================================================================


-- ----------------------------------------------------------------------------
-- 一、能力注册表
-- ----------------------------------------------------------------------------
CREATE TABLE t_agent_registry (
    id           BIGSERIAL    PRIMARY KEY,
    tenant_id    BIGINT       NOT NULL DEFAULT 0,
    capability   VARCHAR(64)  NOT NULL,
    provider     VARCHAR(16)  NOT NULL,
    version      VARCHAR(16)  NOT NULL DEFAULT '1.0',
    endpoint     VARCHAR(512),
    protocol     VARCHAR(32),
    auth_type    VARCHAR(32),
    config_json  TEXT,
    feature_code VARCHAR(64),
    status       SMALLINT     NOT NULL DEFAULT 1,
    priority     INT          NOT NULL DEFAULT 0,
    create_time  TIMESTAMP    NOT NULL DEFAULT now(),
    update_time  TIMESTAMP    NOT NULL DEFAULT now(),
    deleted      SMALLINT     NOT NULL DEFAULT 0
);
COMMENT ON TABLE  t_agent_registry             IS '能力插件注册表（管理端查看/审计）';
COMMENT ON COLUMN t_agent_registry.tenant_id   IS '租户ID，0=系统全局';
COMMENT ON COLUMN t_agent_registry.capability  IS '能力码，如 drawing.parse';
COMMENT ON COLUMN t_agent_registry.provider    IS '提供者类型：local/http/cloud/llm/mock';
COMMENT ON COLUMN t_agent_registry.endpoint    IS '服务地址（外部实现）';
COMMENT ON COLUMN t_agent_registry.protocol    IS '调用协议';
COMMENT ON COLUMN t_agent_registry.auth_type   IS '认证方式：bearer/apikey/header/none';
COMMENT ON COLUMN t_agent_registry.config_json IS '配置 JSON（超时/轮询/参数）';
COMMENT ON COLUMN t_agent_registry.feature_code IS '绑定功能开关码，空表示不校验';
COMMENT ON COLUMN t_agent_registry.status      IS '状态：1启用/0停用';
COMMENT ON COLUMN t_agent_registry.priority    IS '优先级，数值越大越优先';
COMMENT ON COLUMN t_agent_registry.create_time IS '创建时间';
COMMENT ON COLUMN t_agent_registry.update_time IS '更新时间';
COMMENT ON COLUMN t_agent_registry.deleted     IS '逻辑删除：0有效/1已删除';

-- 同租户下同一能力同一提供者只保留一条有效注册
CREATE UNIQUE INDEX uk_agent_registry ON t_agent_registry (tenant_id, capability, provider) WHERE deleted = 0;
CREATE INDEX idx_agent_registry_cap ON t_agent_registry (capability);


-- ----------------------------------------------------------------------------
-- 二、能力调用日志
-- ----------------------------------------------------------------------------
CREATE TABLE t_agent_invocation_log (
    id           BIGSERIAL    PRIMARY KEY,
    tenant_id    BIGINT,
    trace_id     VARCHAR(64),
    capability   VARCHAR(64)  NOT NULL,
    provider     VARCHAR(16),
    version      VARCHAR(16),
    request_hash VARCHAR(128),
    status       VARCHAR(16)  NOT NULL,
    cost_ms      BIGINT       NOT NULL DEFAULT 0,
    cost_meta    TEXT,
    created_at   TIMESTAMP    NOT NULL DEFAULT now()
);
COMMENT ON TABLE  t_agent_invocation_log            IS '能力调用日志（追踪/耗时/状态/成本）';
COMMENT ON COLUMN t_agent_invocation_log.tenant_id  IS '租户ID';
COMMENT ON COLUMN t_agent_invocation_log.trace_id   IS '追踪ID';
COMMENT ON COLUMN t_agent_invocation_log.capability IS '能力码';
COMMENT ON COLUMN t_agent_invocation_log.provider   IS '提供者类型';
COMMENT ON COLUMN t_agent_invocation_log.version    IS '契约版本';
COMMENT ON COLUMN t_agent_invocation_log.request_hash IS '幂等键/请求哈希';
COMMENT ON COLUMN t_agent_invocation_log.status     IS '状态：SUCCESS/NEED_CONFIRM/FAIL';
COMMENT ON COLUMN t_agent_invocation_log.cost_ms    IS '执行耗时（毫秒）';
COMMENT ON COLUMN t_agent_invocation_log.cost_meta  IS '成本元数据 JSON';
COMMENT ON COLUMN t_agent_invocation_log.created_at IS '创建时间';

CREATE INDEX idx_agent_log_cap ON t_agent_invocation_log (tenant_id, capability, created_at DESC);


-- ----------------------------------------------------------------------------
-- 三、前端菜单：能力控制台（智能能力）
-- ----------------------------------------------------------------------------
INSERT INTO t_menu (parent_id, menu_code, menu_name, route_path, component_path, icon, sort_order, feature_code)
SELECT 0, 'agent', '智能能力', 'agent', 'views/agent/AgentConsole', 'MagicStick', 12, NULL
WHERE NOT EXISTS (SELECT 1 FROM t_menu WHERE menu_code = 'agent');

-- 权限点：菜单即权限（t_permission.id = t_menu.id）
INSERT INTO t_permission (id, perm_code, perm_name, module)
SELECT m.id, 'MENU_' || m.id, m.menu_name, m.menu_code
FROM t_menu m WHERE m.menu_code = 'agent'
ON CONFLICT (id) DO NOTHING;

-- ADMIN 授予能力控制台菜单
INSERT INTO t_role_permission (role_id, perm_id)
SELECT r.id, m.id FROM t_role r JOIN t_menu m ON m.menu_code = 'agent'
WHERE r.tenant_id = 1 AND r.role_code = 'ADMIN'
ON CONFLICT DO NOTHING;
