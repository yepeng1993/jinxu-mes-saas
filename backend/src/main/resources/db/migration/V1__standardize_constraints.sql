-- ============================================================================
-- V1__standardize_constraints.sql
-- 目的：统一并收敛“唯一性约束”，规避可空列导致唯一键失效的问题（B-2 / B-7）。
--
-- ⚠️ 执行须知（人工确认后执行，本项目未启用 Flyway 自动迁移）：
--   1. 本脚本为手工迁移脚本，不会随应用启动自动执行。
--   2. 务必先在【测试库】完整验证通过后，再在生产库执行。
--   3. 执行前【必须备份】相关表 / 数据库（例如 pg_dump），以便回滚。
--   4. 建议在用低峰期执行；CREATE UNIQUE INDEX 会对表加锁，大表请评估锁等待。
--   5. 全库唯一索引命名/结构与本脚本保持一致后再上线，避免重复约束。
-- ============================================================================


-- ----------------------------------------------------------------------------
-- 一、t_stock 唯一性收敛
-- ----------------------------------------------------------------------------
-- 背景：既有唯一约束形如
--       (tenant_id, warehouse_id, location_id, material_id, batch_no)，
--       但 location_id / batch_no 均为可空列。PostgreSQL 中 NULL 不参与唯一性判定，
--       导致同一 (tenant, warehouse, material) 下、location_id 或 batch_no 为 NULL 的
--       多行“逻辑重复”，唯一键形同虚设。
-- 方案：改用【表达式唯一索引】，用 COALESCE 将 NULL 归一为具体值
--       （location_id → 0，batch_no → ''）。
-- 注意：t_stock 是库存汇总表，按物理删除设计，【没有 is_deleted 列】，
--       因此本索引【不能】带 WHERE is_deleted = false 条件。
-- ----------------------------------------------------------------------------

-- 1.1 先删除既有的唯一约束（名称由 PostgreSQL 自动生成且长度被截断，故动态查找）
DO $$
DECLARE
    v_conname TEXT;
BEGIN
    SELECT conname
      INTO v_conname
      FROM pg_constraint
     WHERE conrelid = 't_stock'::regclass
       AND contype = 'u'
     LIMIT 1;

    IF v_conname IS NOT NULL THEN
        EXECUTE format('ALTER TABLE t_stock DROP CONSTRAINT %I', v_conname);
        RAISE NOTICE '已删除 t_stock 旧唯一约束: %', v_conname;
    ELSE
        RAISE NOTICE 't_stock 未发现旧唯一约束，跳过';
    END IF;
END $$;

-- 1.2 建立表达式唯一索引（NULL 归一）
CREATE UNIQUE INDEX IF NOT EXISTS uk_stock
    ON t_stock (tenant_id, warehouse_id, material_id,
                COALESCE(location_id, 0), COALESCE(batch_no, ''));


-- ----------------------------------------------------------------------------
-- 二、t_stock_in / t_stock_out 单号唯一性收敛
-- ----------------------------------------------------------------------------
-- 背景：单据号 (doc_no) 应在租户内唯一，此前仅依赖应用层生成、缺少数据库层兜底。
-- 方案：与全库既有规范保持一致，采用 (tenant_id, 业务键, is_deleted) 三段式，
--       这样逻辑删除的单据不会永久占用单号（is_deleted 为 NOT NULL，无 NULL 失效问题）。
-- ----------------------------------------------------------------------------

DROP INDEX IF EXISTS uk_stock_in_doc_no;
CREATE UNIQUE INDEX uk_stock_in_doc_no ON t_stock_in (tenant_id, doc_no, is_deleted);

DROP INDEX IF EXISTS uk_stock_out_doc_no;
CREATE UNIQUE INDEX uk_stock_out_doc_no ON t_stock_out (tenant_id, doc_no, is_deleted);
