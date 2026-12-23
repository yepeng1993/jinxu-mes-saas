-- ============================================================================
-- V2__order_task_interlock.sql
-- 目的：为「工序防错联锁」一期功能补充强制开工留痕字段。
--
-- ⚠️ 执行须知（与 V1 一致，本项目未启用 Flyway 自动迁移）：
--   1. 本脚本为手工迁移脚本，不会随应用启动自动执行。
--   2. 务必先在【测试库】验证通过后，再在生产库执行。
--   3. 执行前必须备份相关表（例如 pg_dump）。
--   4. 两个字段均可空，对既有数据无影响，无需数据回填。
-- ============================================================================

-- 强制开工原因：越过前道工序联锁时填写，正常开工为空
ALTER TABLE t_order_task ADD COLUMN IF NOT EXISTS force_start_reason VARCHAR(200);
COMMENT ON COLUMN t_order_task.force_start_reason IS '强制开工原因（越过前道工序联锁时填写）';

-- 强制开工操作人ID
ALTER TABLE t_order_task ADD COLUMN IF NOT EXISTS force_start_by BIGINT;
COMMENT ON COLUMN t_order_task.force_start_by IS '强制开工操作人ID';
