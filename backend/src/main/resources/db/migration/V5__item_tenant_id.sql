-- =============================================================================
-- V5 单据明细子表租户隔离收口
--
-- 背景：以下 8 张单据明细子表建表时未设 tenant_id，租户隔离只能依赖父单过滤，
--       无法被 MyBatis-Plus 多租户插件（TenantLineInnerInterceptor）强制兜底。
--       本脚本为其补 tenant_id 列并按父单回填，使其纳入插件级强制隔离范围。
--
-- 子表                             父表                   关联列
-- t_sales_order_item               t_sales_order          order_id
-- t_purchase_order_item            t_purchase_order       order_id
-- t_purchase_receipt_item          t_purchase_receipt     receipt_id
-- t_delivery_note_item             t_delivery_note        note_id
-- t_stock_check_item               t_stock_check          check_id
-- t_process_route_item             t_process_route        route_id
-- t_outsourcing_issue_item         t_outsourcing_issue    issue_id
-- t_outsourcing_return_item        t_outsourcing_return   return_id
--
-- 可重复执行：ADD COLUMN / CREATE INDEX 均带 IF NOT EXISTS；回填仅补 tenant_id 为空的行。
-- 回填完整性：若父单缺失导致仍有 NULL，脚本以异常终止，绝不带着脏数据继续。
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 第一步：加列 + 按父单回填 tenant_id
-- -----------------------------------------------------------------------------
ALTER TABLE t_sales_order_item ADD COLUMN IF NOT EXISTS tenant_id BIGINT;
UPDATE t_sales_order_item c SET tenant_id = p.tenant_id
    FROM t_sales_order p WHERE p.id = c.order_id AND c.tenant_id IS NULL;

ALTER TABLE t_purchase_order_item ADD COLUMN IF NOT EXISTS tenant_id BIGINT;
UPDATE t_purchase_order_item c SET tenant_id = p.tenant_id
    FROM t_purchase_order p WHERE p.id = c.order_id AND c.tenant_id IS NULL;

ALTER TABLE t_purchase_receipt_item ADD COLUMN IF NOT EXISTS tenant_id BIGINT;
UPDATE t_purchase_receipt_item c SET tenant_id = p.tenant_id
    FROM t_purchase_receipt p WHERE p.id = c.receipt_id AND c.tenant_id IS NULL;

ALTER TABLE t_delivery_note_item ADD COLUMN IF NOT EXISTS tenant_id BIGINT;
UPDATE t_delivery_note_item c SET tenant_id = p.tenant_id
    FROM t_delivery_note p WHERE p.id = c.note_id AND c.tenant_id IS NULL;

ALTER TABLE t_stock_check_item ADD COLUMN IF NOT EXISTS tenant_id BIGINT;
UPDATE t_stock_check_item c SET tenant_id = p.tenant_id
    FROM t_stock_check p WHERE p.id = c.check_id AND c.tenant_id IS NULL;

ALTER TABLE t_process_route_item ADD COLUMN IF NOT EXISTS tenant_id BIGINT;
UPDATE t_process_route_item c SET tenant_id = p.tenant_id
    FROM t_process_route p WHERE p.id = c.route_id AND c.tenant_id IS NULL;

ALTER TABLE t_outsourcing_issue_item ADD COLUMN IF NOT EXISTS tenant_id BIGINT;
UPDATE t_outsourcing_issue_item c SET tenant_id = p.tenant_id
    FROM t_outsourcing_issue p WHERE p.id = c.issue_id AND c.tenant_id IS NULL;

ALTER TABLE t_outsourcing_return_item ADD COLUMN IF NOT EXISTS tenant_id BIGINT;
UPDATE t_outsourcing_return_item c SET tenant_id = p.tenant_id
    FROM t_outsourcing_return p WHERE p.id = c.return_id AND c.tenant_id IS NULL;

-- -----------------------------------------------------------------------------
-- 第二步：回填完整性断言（任何一张表残留 NULL 即中止，避免带着隔离缺口上线）
-- -----------------------------------------------------------------------------
DO $$
DECLARE
    item_table TEXT;
    null_cnt   BIGINT;
BEGIN
    FOREACH item_table IN ARRAY ARRAY[
        't_sales_order_item', 't_purchase_order_item', 't_purchase_receipt_item',
        't_delivery_note_item', 't_stock_check_item', 't_process_route_item',
        't_outsourcing_issue_item', 't_outsourcing_return_item'
    ] LOOP
        EXECUTE format('SELECT count(1) FROM %I WHERE tenant_id IS NULL', item_table) INTO null_cnt;
        IF null_cnt > 0 THEN
            RAISE EXCEPTION '租户回填完整性校验失败：表 % 仍有 % 行 tenant_id 为空（父单缺失）', item_table, null_cnt;
        END IF;
    END LOOP;
    RAISE NOTICE '租户回填完整性校验通过：8 张明细子表 tenant_id 均已回填';
END $$;

-- -----------------------------------------------------------------------------
-- 第三步：置非空 + 外键 + 索引
-- 索引口径与既有表一致（tenant_id 打头），同时覆盖「父键 + 租户」的固定查询形态，
-- 并为外键列补上 PostgreSQL 不会自动创建的被引用侧索引。
-- -----------------------------------------------------------------------------
ALTER TABLE t_sales_order_item ALTER COLUMN tenant_id SET NOT NULL;
ALTER TABLE t_sales_order_item DROP CONSTRAINT IF EXISTS fk_sales_order_item_tenant;
ALTER TABLE t_sales_order_item ADD CONSTRAINT fk_sales_order_item_tenant
    FOREIGN KEY (tenant_id) REFERENCES t_tenant (id);
CREATE INDEX IF NOT EXISTS idx_sales_order_item_tenant ON t_sales_order_item (tenant_id, order_id);

ALTER TABLE t_purchase_order_item ALTER COLUMN tenant_id SET NOT NULL;
ALTER TABLE t_purchase_order_item DROP CONSTRAINT IF EXISTS fk_purchase_order_item_tenant;
ALTER TABLE t_purchase_order_item ADD CONSTRAINT fk_purchase_order_item_tenant
    FOREIGN KEY (tenant_id) REFERENCES t_tenant (id);
CREATE INDEX IF NOT EXISTS idx_purchase_order_item_tenant ON t_purchase_order_item (tenant_id, order_id);

ALTER TABLE t_purchase_receipt_item ALTER COLUMN tenant_id SET NOT NULL;
ALTER TABLE t_purchase_receipt_item DROP CONSTRAINT IF EXISTS fk_purchase_receipt_item_tenant;
ALTER TABLE t_purchase_receipt_item ADD CONSTRAINT fk_purchase_receipt_item_tenant
    FOREIGN KEY (tenant_id) REFERENCES t_tenant (id);
CREATE INDEX IF NOT EXISTS idx_purchase_receipt_item_tenant ON t_purchase_receipt_item (tenant_id, receipt_id);

ALTER TABLE t_delivery_note_item ALTER COLUMN tenant_id SET NOT NULL;
ALTER TABLE t_delivery_note_item DROP CONSTRAINT IF EXISTS fk_delivery_note_item_tenant;
ALTER TABLE t_delivery_note_item ADD CONSTRAINT fk_delivery_note_item_tenant
    FOREIGN KEY (tenant_id) REFERENCES t_tenant (id);
CREATE INDEX IF NOT EXISTS idx_delivery_note_item_tenant ON t_delivery_note_item (tenant_id, note_id);

ALTER TABLE t_stock_check_item ALTER COLUMN tenant_id SET NOT NULL;
ALTER TABLE t_stock_check_item DROP CONSTRAINT IF EXISTS fk_stock_check_item_tenant;
ALTER TABLE t_stock_check_item ADD CONSTRAINT fk_stock_check_item_tenant
    FOREIGN KEY (tenant_id) REFERENCES t_tenant (id);
CREATE INDEX IF NOT EXISTS idx_stock_check_item_tenant ON t_stock_check_item (tenant_id, check_id);

ALTER TABLE t_process_route_item ALTER COLUMN tenant_id SET NOT NULL;
ALTER TABLE t_process_route_item DROP CONSTRAINT IF EXISTS fk_process_route_item_tenant;
ALTER TABLE t_process_route_item ADD CONSTRAINT fk_process_route_item_tenant
    FOREIGN KEY (tenant_id) REFERENCES t_tenant (id);
CREATE INDEX IF NOT EXISTS idx_process_route_item_tenant ON t_process_route_item (tenant_id, route_id);

ALTER TABLE t_outsourcing_issue_item ALTER COLUMN tenant_id SET NOT NULL;
ALTER TABLE t_outsourcing_issue_item DROP CONSTRAINT IF EXISTS fk_outsourcing_issue_item_tenant;
ALTER TABLE t_outsourcing_issue_item ADD CONSTRAINT fk_outsourcing_issue_item_tenant
    FOREIGN KEY (tenant_id) REFERENCES t_tenant (id);
CREATE INDEX IF NOT EXISTS idx_outsourcing_issue_item_tenant ON t_outsourcing_issue_item (tenant_id, issue_id);

ALTER TABLE t_outsourcing_return_item ALTER COLUMN tenant_id SET NOT NULL;
ALTER TABLE t_outsourcing_return_item DROP CONSTRAINT IF EXISTS fk_outsourcing_return_item_tenant;
ALTER TABLE t_outsourcing_return_item ADD CONSTRAINT fk_outsourcing_return_item_tenant
    FOREIGN KEY (tenant_id) REFERENCES t_tenant (id);
CREATE INDEX IF NOT EXISTS idx_outsourcing_return_item_tenant ON t_outsourcing_return_item (tenant_id, return_id);
