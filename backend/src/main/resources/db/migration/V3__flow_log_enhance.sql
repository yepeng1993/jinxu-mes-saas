-- ============================================================================
-- V3 单据操作日志增强
--
-- 目标：t_flow_log 支持完整审计语义 —— 谁、何时、对哪张单、做了什么、
--       状态从什么变成什么（含系统自动操作）
--
-- 说明：
--   1. 本表为「只增不改不删」的审计日志，不提供修改/删除入口
--   2. biz_type 由原注释的缩写口径（PO/SO）改为语义化编码：
--      PO 存在歧义（生产工单 Production Order / 采购订单 Purchase Order），
--      统一改用全称编码，取值见 com.jinxu.mes.enums.FlowBizTypeEnum
-- ============================================================================

ALTER TABLE t_flow_log
    ADD COLUMN IF NOT EXISTS biz_no        VARCHAR(64),
    ADD COLUMN IF NOT EXISTS operator_name VARCHAR(64),
    ADD COLUMN IF NOT EXISTS operator_type SMALLINT NOT NULL DEFAULT 1,
    ADD COLUMN IF NOT EXISTS from_status   VARCHAR(32),
    ADD COLUMN IF NOT EXISTS to_status     VARCHAR(32);

COMMENT ON COLUMN t_flow_log.biz_type      IS '单据类型，取值见 FlowBizTypeEnum';
COMMENT ON COLUMN t_flow_log.biz_no        IS '单据编号快照，便于日志直接展示无需回查主表';
COMMENT ON COLUMN t_flow_log.action        IS '动作编码，取值见 FlowActionEnum';
COMMENT ON COLUMN t_flow_log.content       IS '动作说明（变更摘要）';
COMMENT ON COLUMN t_flow_log.operator_id   IS '操作人ID；系统自动操作时为 NULL';
COMMENT ON COLUMN t_flow_log.operator_name IS '操作人姓名快照，防止改名/离职后无法追溯';
COMMENT ON COLUMN t_flow_log.operator_type IS '操作来源：1=人工 2=系统 3=定时任务，取值见 FlowOperatorTypeEnum';
COMMENT ON COLUMN t_flow_log.from_status   IS '变更前状态码，无状态变更时为空';
COMMENT ON COLUMN t_flow_log.to_status     IS '变更后状态码，无状态变更时为空';

-- 单据时间线查询索引：WHERE tenant_id=? AND biz_type=? AND biz_id=? ORDER BY created_at DESC
DROP INDEX IF EXISTS idx_flow_log;
CREATE INDEX idx_flow_log ON t_flow_log (tenant_id, biz_type, biz_id, created_at DESC);
