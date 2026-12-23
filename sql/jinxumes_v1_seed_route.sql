-- ============================================================================
-- 增量种子：工艺路线（t_process_route / t_process_route_item）
-- 说明：t_process_route 原无任何种子数据，导致「按工艺路线展开派工任务」恒为 0 条。
-- 本文件为增量脚本，不改动既有 seed 语义，可重复执行（幂等）。
-- 关联方式：按 t_process.process_code 子查询取值，避免硬编码 process id。
-- 演示租户：tenant_id = 1（metal_demo）
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 1) 产品 1（PRD-001 钣金外壳A型）默认工艺路线：
--    激光切割 → 冲压 → 折弯 → 焊接 → 喷塑外协（5 道工序）
-- ----------------------------------------------------------------------------
INSERT INTO t_process_route (tenant_id, product_id, route_name, is_default, remark)
SELECT 1, 1, '钣金外壳A型默认工艺路线', TRUE, '增量种子：默认路线'
WHERE NOT EXISTS (
    SELECT 1 FROM t_process_route WHERE tenant_id = 1 AND product_id = 1
);

INSERT INTO t_process_route_item
    (route_id, seq_no, process_id, process_name_snapshot, unit_price, standard_time, is_outsource)
SELECT r.id, v.seq_no, p.id, p.process_name, p.unit_price, p.standard_time, p.is_outsource
FROM t_process_route r
CROSS JOIN (VALUES
        (1, 'P-LASER'),
        (2, 'P-PUNCH'),
        (3, 'P-BEND'),
        (4, 'P-WELD'),
        (5, 'P-COATING')
    ) AS v(seq_no, code)
JOIN t_process p ON p.tenant_id = 1 AND p.is_deleted = FALSE AND p.process_code = v.code
WHERE r.tenant_id = 1
  AND r.product_id = 1
  AND NOT EXISTS (
      SELECT 1 FROM t_process_route_item i
      WHERE i.route_id = r.id AND i.seq_no = v.seq_no
  );

-- ----------------------------------------------------------------------------
-- 2) 产品 2（PRD-002 冲压支架B型）默认工艺路线：
--    冲压 → 折弯 → 焊接（3 道工序）
-- ----------------------------------------------------------------------------
INSERT INTO t_process_route (tenant_id, product_id, route_name, is_default, remark)
SELECT 1, 2, '冲压支架B型默认工艺路线', TRUE, '增量种子：默认路线'
WHERE NOT EXISTS (
    SELECT 1 FROM t_process_route WHERE tenant_id = 1 AND product_id = 2
);

INSERT INTO t_process_route_item
    (route_id, seq_no, process_id, process_name_snapshot, unit_price, standard_time, is_outsource)
SELECT r.id, v.seq_no, p.id, p.process_name, p.unit_price, p.standard_time, p.is_outsource
FROM t_process_route r
CROSS JOIN (VALUES
        (1, 'P-PUNCH'),
        (2, 'P-BEND'),
        (3, 'P-WELD')
    ) AS v(seq_no, code)
JOIN t_process p ON p.tenant_id = 1 AND p.is_deleted = FALSE AND p.process_code = v.code
WHERE r.tenant_id = 1
  AND r.product_id = 2
  AND NOT EXISTS (
      SELECT 1 FROM t_process_route_item i
      WHERE i.route_id = r.id AND i.seq_no = v.seq_no
  );
