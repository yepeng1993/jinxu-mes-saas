-- ============================================================================
-- V5 第一批加固脚本（幂等，可重复执行）
-- 适用：PostgreSQL 12+
-- 说明：本项目未接入 Flyway（与 V1~V4 一致），需手工执行：
--       psql "$DSN" -v ON_ERROR_STOP=1 -f V5__first_batch_hardening.sql
--
-- 背景（本次代码审查实测结论）：V1 脚本从未在库上执行，t_stock 仍是含可空列的旧唯一索引
-- （location_id / batch_no 为 NULL 时互不判重），且 t_stock_in / t_stock_out / t_waste /
-- t_stock_check 均无单号唯一索引、t_wage_record 无幂等索引、t_user 仍有 6 个明文口令账号。
-- 本脚本一次性补齐，并配套代码改动：
--   1) StockInService 入库改为 ON CONFLICT(...) 原子 upsert（依赖 uk_stock 表达式索引）
--   2) OrderReportService 改为「工单/任务行锁 + 原子累加」
--   3) WageRecordService 按 report_id 幂等计件（依赖 report_id + uk_wage_report）
--   4) 登录只允许 BCrypt 校验（明文回退已删除，存量明文口令在此统一迁移为 BCrypt）
-- ============================================================================

BEGIN;

-- ---------------------------------------------------------------------------
-- 1) t_stock：唯一索引改为「NULL 与 0 / '' 等价」的表达式索引
--    预检：若已存在重复库存行则中止（需先人工合并，否则索引无法建立）
-- ---------------------------------------------------------------------------
DO $$
DECLARE
    dup_rows integer;
BEGIN
    SELECT count(*) INTO dup_rows
    FROM (
        SELECT 1
        FROM t_stock
        GROUP BY tenant_id, warehouse_id, material_id,
                 COALESCE(location_id, 0), COALESCE(batch_no, '')
        HAVING count(*) > 1
    ) x;

    IF dup_rows > 0 THEN
        RAISE EXCEPTION 'V5 中止：t_stock 存在 % 组重复库存行，请先合并后再执行', dup_rows;
    END IF;
END
$$;

-- 删除旧唯一约束/索引（名字为 PG 自动截断生成，含可空列，NULL 不判重）
-- 旧对象是「表约束」而非裸索引，必须先 DROP CONSTRAINT；再清理同名裸索引与历史 uk_stock
ALTER TABLE t_stock DROP CONSTRAINT IF EXISTS t_stock_tenant_id_warehouse_id_location_id_material_id_batc_key;
DROP INDEX IF EXISTS t_stock_tenant_id_warehouse_id_location_id_material_id_batc_key;
DROP INDEX IF EXISTS uk_stock;

-- 与 StockInService 的 ON CONFLICT 冲突目标必须逐字一致
CREATE UNIQUE INDEX uk_stock ON t_stock (
    tenant_id,
    warehouse_id,
    material_id,
    COALESCE(location_id, 0),
    COALESCE(batch_no, '')
);

-- 库存在应用层已用行锁防负库存，这里补 DB 兜底约束
ALTER TABLE t_stock DROP CONSTRAINT IF EXISTS ck_stock_quantity_non_negative;
ALTER TABLE t_stock ADD CONSTRAINT ck_stock_quantity_non_negative CHECK (quantity >= 0);

-- ---------------------------------------------------------------------------
-- 2) 单据号唯一（防止单号生成竞态产生重复单据）
--    is_deleted 参与索引，保证逻辑删除后可复用单号
-- ---------------------------------------------------------------------------
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.columns
               WHERE table_name = 't_stock_in' AND column_name = 'is_deleted') THEN
        CREATE UNIQUE INDEX IF NOT EXISTS uk_stock_in_doc_no
            ON t_stock_in (tenant_id, doc_no, is_deleted);
    END IF;

    IF EXISTS (SELECT 1 FROM information_schema.columns
               WHERE table_name = 't_stock_out' AND column_name = 'is_deleted') THEN
        CREATE UNIQUE INDEX IF NOT EXISTS uk_stock_out_doc_no
            ON t_stock_out (tenant_id, doc_no, is_deleted);
    END IF;
END
$$;

-- t_waste 有 is_deleted；t_stock_check 无 is_deleted（保持与该表既有结构一致）
CREATE UNIQUE INDEX IF NOT EXISTS uk_waste_no ON t_waste (tenant_id, waste_no, is_deleted);
CREATE UNIQUE INDEX IF NOT EXISTS uk_stock_check_no ON t_stock_check (tenant_id, check_no);

-- ---------------------------------------------------------------------------
-- 3) 计件工资幂等：按报工记录唯一，避免重复/并发报工重复计件
-- ---------------------------------------------------------------------------
ALTER TABLE t_wage_record ADD COLUMN IF NOT EXISTS report_id bigint;

CREATE UNIQUE INDEX IF NOT EXISTS uk_wage_report
    ON t_wage_record (tenant_id, report_id)
    WHERE report_id IS NOT NULL;

-- ---------------------------------------------------------------------------
-- 4) 存量明文口令迁移为 BCrypt（登录已禁止明文回退，不迁移将无法登录）
--    仅处理非 BCrypt 行（$2a$/$2b$/$2y$ 前缀），已哈希账号不受影响
-- ---------------------------------------------------------------------------
CREATE EXTENSION IF NOT EXISTS pgcrypto;

UPDATE t_user
SET password_hash = crypt(password_hash, gen_salt('bf', 10)),
    updated_at    = now()
WHERE password_hash IS NOT NULL
  AND password_hash !~ '^\$2[aby]\$';

COMMIT;

-- ---------------------------------------------------------------------------
-- 执行后自检（可单独运行）
-- ---------------------------------------------------------------------------
-- 1. 索引是否就位：
--    SELECT tablename, indexname, indexdef FROM pg_indexes
--     WHERE tablename IN ('t_stock','t_stock_in','t_stock_out','t_waste','t_stock_check','t_wage_record')
--     ORDER BY 1,2;
-- 2. 是否还有明文口令：
--    SELECT count(*) FROM t_user WHERE password_hash !~ '^\$2[aby]\$';
