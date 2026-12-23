-- ============================================================================
-- V6__idempotency_request_id.sql
-- 目的：为写操作补「客户端请求号」幂等约束，解决网络重试 / 离线队列补传造成的重复入账。
--
-- ⚠️ 本脚本为手工迁移脚本（项目未启用 Flyway 自动迁移），执行前请先 pg_dump 备份。
--   1. 请求号由前端在每次提交时生成（同一逻辑操作重试时保持不变）。
--   2. 使用部分唯一索引：历史数据 request_id 为空不受影响。
-- ============================================================================

-- 报工 / 完工：同一租户同一请求号只允许一条报工记录
ALTER TABLE t_order_report ADD COLUMN IF NOT EXISTS request_id varchar(64);
CREATE UNIQUE INDEX IF NOT EXISTS uk_order_report_request
    ON t_order_report (tenant_id, request_id)
    WHERE request_id IS NOT NULL AND is_deleted = false;

-- 入库单
ALTER TABLE t_stock_in ADD COLUMN IF NOT EXISTS request_id varchar(64);
CREATE UNIQUE INDEX IF NOT EXISTS uk_stock_in_request
    ON t_stock_in (tenant_id, request_id)
    WHERE request_id IS NOT NULL AND is_deleted = false;

-- 出库单
ALTER TABLE t_stock_out ADD COLUMN IF NOT EXISTS request_id varchar(64);
CREATE UNIQUE INDEX IF NOT EXISTS uk_stock_out_request
    ON t_stock_out (tenant_id, request_id)
    WHERE request_id IS NOT NULL AND is_deleted = false;
