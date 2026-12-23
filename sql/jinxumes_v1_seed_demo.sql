-- =====================================================================
-- 金序 MES 演示数据（增量脚本）
-- ---------------------------------------------------------------------
-- 依赖：01-schema.sql（表结构）、02-seed.sql（基础档案与账号）、
--       03-seed-route.sql（产品工艺路线，派工任务展开依赖它）
-- 性质：幂等——每段均以业务编码/单号为键做 NOT EXISTS 守卫，可重复执行；
--       仅用于演示环境，生产环境请勿执行。
-- 覆盖：客户/供应商/物料/不良原因/模具与领用修模/BOM/实时库存/
--       销售订单与明细/送货单/采购订单与明细/工单与派工任务与报工/
--       出入库单/外协发料回料费用/余料废料/质检与不良/盘点/制造费用/计件工资
-- 约定：tenant_id 固定为 1（metal_demo 演示租户）；
--       销售订单明细沿用既有约定 material_id 存产品 ID（1=钣金外壳A型，2=冲压支架B型），
--       以便「销售订单 → 生成工单」按产品正确展开工艺路线。
-- =====================================================================

BEGIN;

-- ---------------------------------------------------------------------
-- 0. 修正既有演示数据小瑕疵：M8 螺栓规格缺失
-- ---------------------------------------------------------------------
UPDATE t_material
SET spec = 'M8×25', updated_at = now()
WHERE tenant_id = 1 AND material_code = 'MT-SCREW-8M' AND (spec IS NULL OR spec = '');

-- ---------------------------------------------------------------------
-- 1. 客户档案
-- ---------------------------------------------------------------------
INSERT INTO t_customer (tenant_id, customer_code, customer_name, contact_name, contact_phone,
                        address, settle_method, tax_no, remark, created_at, updated_at, is_deleted)
SELECT 1, v.code, v.name, v.contact, v.phone, v.addr, v.settle, v.tax, v.remark, now(), now(), false
FROM (VALUES
    ('C-003', '成都精诚机电设备有限公司', '李建国', '028-8523-6611', '成都市郫都区现代工业港北区', 'MONTHLY', '91510100MA6C3K1X2B', '月结30天'),
    ('C-004', '重庆恒通新能源科技有限公司', '王海', '023-6789-2200', '重庆市璧山区高新技术产业园', 'MONTHLY', '91500120MA5U8P7Y4C', '新能源电池壳配套'),
    ('C-005', '四川长虹电器配套厂', '刘晓梅', '0816-231-8890', '绵阳市高新区绵兴东路', 'MONTHLY', '91510700MA62T9H1XF', '家电钣金件年框'),
    ('C-006', '贵阳轨道交通装备有限公司', '杨志强', '0851-8476-3312', '贵阳市观山湖区装备制造基地', 'PREPAID', '91520100MA6DJ4L83N', '需提供材质证明'),
    ('C-007', '昆明海力机箱机柜制造厂', '赵敏', '0871-6358-7702', '昆明市经开区信息产业基地', 'MONTHLY', '91530100MA6KQ8W55R', '机箱机柜钣金')
) AS v(code, name, contact, phone, addr, settle, tax, remark)
WHERE NOT EXISTS (SELECT 1 FROM t_customer c WHERE c.tenant_id = 1 AND c.customer_code = v.code);

-- ---------------------------------------------------------------------
-- 2. 供应商档案
-- ---------------------------------------------------------------------
INSERT INTO t_supplier (tenant_id, supplier_code, supplier_name, contact_name, contact_phone,
                        address, supply_type, remark, created_at, updated_at, is_deleted)
SELECT 1, v.code, v.name, v.contact, v.phone, v.addr, v.stype, v.remark, now(), now(), false
FROM (VALUES
    ('S-003', '攀钢集团成都钢贸有限公司', '周涛', '028-8431-5566', '成都市青白江区钢材物流园', 'RAW_MATERIAL', '冷轧/镀锌板材主供'),
    ('S-004', '成都渝北五金标准件商行', '陈斌', '028-8765-1190', '成都市金牛区量力钢材城', 'RAW_MATERIAL', '螺栓螺母垫圈'),
    ('S-005', '成都鑫达表面处理有限公司', '邓超', '028-8877-2264', '成都市新都区工业东区', 'OUTSOURCING', '喷塑/电镀外协'),
    ('S-006', '重庆精工模具制造有限公司', '何平', '023-6632-4478', '重庆市九龙坡区西彭工业园', 'OUTSOURCING', '冲压模与夹具制作维修')
) AS v(code, name, contact, phone, addr, stype, remark)
WHERE NOT EXISTS (SELECT 1 FROM t_supplier s WHERE s.tenant_id = 1 AND s.supplier_code = v.code);

-- ---------------------------------------------------------------------
-- 3. 物料档案（板材按张/吨双计量，sheet_weight 由板幅×密度自动推算）
-- ---------------------------------------------------------------------
INSERT INTO t_material (tenant_id, material_code, material_name, spec, unit, purchase_unit,
                        safety_stock, is_plate, material_grade, thickness_mm, width_mm, length_mm,
                        density, sheet_weight, ton_to_sheet, unit_price, remark,
                        created_at, updated_at, is_deleted)
SELECT 1, v.code, v.name, v.spec, v.unit, v.punit, v.safety, v.is_plate, v.grade, v.th, v.w, v.l, v.density,
       CASE WHEN v.is_plate THEN round(v.th * v.w * v.l * v.density / 1000000, 4) END,
       CASE WHEN v.is_plate THEN round(1000 / (v.th * v.w * v.l * v.density / 1000000), 4) END,
       v.price, v.remark, now(), now(), false
FROM (VALUES
    ('MT-PL-Q235-3.0',   'Q235 冷轧钢板',   '3.0×1500×3000',  'PCS', 'TON', 5::numeric,  true,  'Q235',   3.0::numeric, 1500::numeric, 3000::numeric, 7.85::numeric, 5600::numeric,  '常规结构件原料'),
    ('MT-PL-Q235-4.0',   'Q235 冷轧钢板',   '4.0×1500×3000',  'PCS', 'TON', 3::numeric,  true,  'Q235',   4.0,          1500,          3000,          7.85,          5480,          '重载支架用'),
    ('MT-PL-SPCC-1.2',   'SPCC 冷轧薄板',   '1.2×1000×2000',  'PCS', 'TON', 8::numeric,  true,  'SPCC',   1.2,          1000,          2000,          7.85,          6120,          '外观件用'),
    ('MT-PL-SPCC-0.8',   'SPCC 冷轧薄板',   '0.8×1000×2000',  'PCS', 'TON', 8::numeric,  true,  'SPCC',   0.8,          1000,          2000,          7.85,          6280,          '薄壁罩壳用'),
    ('MT-PL-SUS304-1.5', 'SUS304 不锈钢板', '1.5×1250×2500',  'PCS', 'TON', 2::numeric,  true,  'SUS304', 1.5,          1250,          2500,          7.93,          18500,         '防腐/食品级场景'),
    ('MT-PL-AL5052-2.5', '5052 铝板',       '2.5×1250×2500',  'PCS', 'TON', 2::numeric,  true,  '5052',   2.5,          1250,          2500,          2.70,          19800,         '轻量化机箱用'),
    ('MT-SCREW-6M',      'M6 螺栓',         'M6×20',          'PCS', NULL,  2000::numeric, false, NULL,     NULL,         NULL,          NULL,          NULL,          0.0300,        '五金标准件'),
    ('MT-NUT-8M',        'M8 螺母',         'M8',             'PCS', NULL,  2000::numeric, false, NULL,     NULL,         NULL,          NULL,          NULL,          0.0500,        '五金标准件'),
    ('MT-WASHER-8',      'M8 平垫圈',       'M8',             'PCS', NULL,  3000::numeric, false, NULL,     NULL,         NULL,          NULL,          NULL,          0.0200,        '五金标准件'),
    ('MT-HINGE-01',      '不锈钢合页',      '4寸',            'PCS', NULL,  100::numeric,  false, NULL,     NULL,         NULL,          NULL,          NULL,          3.5000,        '机柜配件'),
    ('MT-PAINT-GY01',    '环氧粉末涂料(灰)', '25kg/桶',       'KG',  NULL,  50::numeric,   false, NULL,     NULL,         NULL,          NULL,          NULL,          42.0000,       '喷塑外协辅料'),
    ('MT-PKG-CTN01',     '瓦楞纸箱',        'M号',            'PCS', NULL,  200::numeric,  false, NULL,     NULL,         NULL,          NULL,          NULL,          4.2000,        '成品包装')
) AS v(code, name, spec, unit, punit, safety, is_plate, grade, th, w, l, density, price, remark)
WHERE NOT EXISTS (SELECT 1 FROM t_material m WHERE m.tenant_id = 1 AND m.material_code = v.code);

-- 3.1 自愈：既有板材的双计量字段按板幅×密度重算（单张kg；1吨的张数 = 1000 / 单张kg）
UPDATE t_material
SET sheet_weight = round(thickness_mm * width_mm * length_mm * density / 1000000, 4),
    ton_to_sheet = round(1000 / NULLIF(thickness_mm * width_mm * length_mm * density / 1000000, 0), 4),
    updated_at   = now()
WHERE tenant_id = 1 AND is_plate = true
  AND thickness_mm IS NOT NULL AND width_mm IS NOT NULL AND length_mm IS NOT NULL AND density IS NOT NULL;

-- ---------------------------------------------------------------------
-- 4. 不良原因基础数据（不良记录下拉依赖）
-- ---------------------------------------------------------------------
INSERT INTO t_defect_reason (tenant_id, code, name, category)
SELECT 1, v.code, v.name, v.category
FROM (VALUES
    ('DR-01', '尺寸超差',   '尺寸'),
    ('DR-02', '表面划伤',   '外观'),
    ('DR-03', '毛刺未清',   '外观'),
    ('DR-04', '孔位偏移',   '尺寸'),
    ('DR-05', '焊接气孔',   '工艺'),
    ('DR-06', '涂层色差',   '外观')
) AS v(code, name, category)
WHERE NOT EXISTS (SELECT 1 FROM t_defect_reason d WHERE d.tenant_id = 1 AND d.code = v.code);

-- ---------------------------------------------------------------------
-- 5. 模具档案 + 领用归还 + 修模记录
-- ---------------------------------------------------------------------
INSERT INTO t_mold (tenant_id, mold_code, mold_name, product_id, type, warning_stroke, max_stroke,
                    current_stroke, status, location, purchase_date, remark,
                    created_at, updated_at, is_deleted)
SELECT 1, v.code, v.name, p.id, v.mtype, v.warn, v.maxs, v.cur, v.status, v.loc, v.pdate::date, v.remark,
       now(), now(), false
FROM (VALUES
    ('MD-PRD-002-A', '支架B型冲压模', 'PRD-002', 'DIE',     15000::numeric, 25000::numeric, 8200::numeric, 1, '冲压车间-A架3层', '2025-03-18', '常用模，注意保养'),
    ('MD-PRD-001-B', '外壳A型折弯模', 'PRD-001', 'FIXTURE', 10000::numeric, 20000::numeric, 9600::numeric, 1, '折弯车间-模具柜', '2025-06-02', '寿命接近预警'),
    ('MD-LASER-FIX', '激光切割夹具',   'PRD-001', 'FIXTURE',  8000::numeric, 15000::numeric, 3100::numeric, 2, '外协-鑫达',       '2025-09-11', '定位块磨损返修中')
) AS v(code, name, pcode, mtype, warn, maxs, cur, status, loc, pdate, remark)
JOIN t_product p ON p.tenant_id = 1 AND p.product_code = v.pcode
WHERE NOT EXISTS (SELECT 1 FROM t_mold m WHERE m.tenant_id = 1 AND m.mold_code = v.code);

INSERT INTO t_mold_usage (tenant_id, mold_id, order_id, user_id, check_out_at, check_in_at, stroke_added, remark,
                          created_at, updated_at, is_deleted)
SELECT 1, m.id, o.id, 4, DATE '2026-11-12' + TIME '08:30', DATE '2026-11-12' + TIME '17:20', 2200, '外壳A型折弯',
       now(), now(), false
FROM t_mold m
LEFT JOIN t_production_order o ON o.tenant_id = 1 AND o.order_no = 'MO-20261112-001'
WHERE m.tenant_id = 1 AND m.mold_code = 'MD-PRD-001-B'
  AND NOT EXISTS (SELECT 1 FROM t_mold_usage u WHERE u.mold_id = m.id AND u.check_out_at = DATE '2026-11-12' + TIME '08:30');

INSERT INTO t_mold_usage (tenant_id, mold_id, order_id, user_id, check_out_at, check_in_at, stroke_added, remark,
                          created_at, updated_at, is_deleted)
SELECT 1, m.id, o.id, 4, DATE '2026-11-13' + TIME '08:15', NULL, 1600, '支架B型冲压（在机）',
       now(), now(), false
FROM t_mold m
LEFT JOIN t_production_order o ON o.tenant_id = 1 AND o.order_no = 'MO-20261112-002'
WHERE m.tenant_id = 1 AND m.mold_code = 'MD-PRD-002-A'
  AND NOT EXISTS (SELECT 1 FROM t_mold_usage u WHERE u.mold_id = m.id AND u.check_out_at = DATE '2026-11-13' + TIME '08:15');

INSERT INTO t_mold_repair (tenant_id, mold_id, repair_date, repair_content, repair_cost, done_at, remark,
                           created_at, updated_at, is_deleted)
SELECT 1, m.id, DATE '2026-11-08', '折弯角度校正、下模垫片更换', 260.00, DATE '2026-11-08' + TIME '16:40', '已恢复生产',
       now(), now(), false
FROM t_mold m
WHERE m.tenant_id = 1 AND m.mold_code = 'MD-PRD-001-B'
  AND NOT EXISTS (SELECT 1 FROM t_mold_repair r WHERE r.mold_id = m.id AND r.repair_date = DATE '2026-11-08');

INSERT INTO t_mold_repair (tenant_id, mold_id, repair_date, repair_content, repair_cost, done_at, remark,
                           created_at, updated_at, is_deleted)
SELECT 1, m.id, DATE '2026-11-12', '定位块磨损更换（外发鑫达）', 480.00, NULL, '维修中',
       now(), now(), false
FROM t_mold m
WHERE m.tenant_id = 1 AND m.mold_code = 'MD-LASER-FIX'
  AND NOT EXISTS (SELECT 1 FROM t_mold_repair r WHERE r.mold_id = m.id AND r.repair_date = DATE '2026-11-12');

-- ---------------------------------------------------------------------
-- 6. BOM 用料补齐（产品可直接复用后端现有 BOM 接口验证）
-- ---------------------------------------------------------------------
INSERT INTO t_bom (tenant_id, product_id, parent_bom_id, material_id, quantity, scrap_rate, remark)
SELECT 1, p.id, NULL, m.id, v.qty, v.scrap, v.remark
FROM (VALUES
    ('PRD-001', 'MT-HINGE-01',   2.0000::numeric, 0.0050::numeric, '合页'),
    ('PRD-001', 'MT-PAINT-GY01', 0.1500,          0.0600,          '喷塑涂料'),
    ('PRD-001', 'MT-PKG-CTN01',  1.0000,          0.0000,          '成品包装'),
    ('PRD-001', 'MT-WASHER-8',   8.0000,          0.0200,          '装配垫圈'),
    ('PRD-002', 'MT-NUT-8M',     4.0000,          0.0200,          '装配螺母'),
    ('PRD-002', 'MT-WASHER-8',   4.0000,          0.0200,          '装配垫圈')
) AS v(pcode, mcode, qty, scrap, remark)
JOIN t_product p ON p.tenant_id = 1 AND p.product_code = v.pcode
JOIN t_material m ON m.tenant_id = 1 AND m.material_code = v.mcode
WHERE NOT EXISTS (SELECT 1 FROM t_bom b WHERE b.tenant_id = 1 AND b.product_id = p.id AND b.material_id = m.id);

-- ---------------------------------------------------------------------
-- 7. 实时库存（原材料仓；板材按张入库并自动折算吨位）
-- ---------------------------------------------------------------------
INSERT INTO t_stock (tenant_id, warehouse_id, location_id, material_id, batch_no,
                     quantity, quantity_ton, quantity_sheet, avg_unit_cost, last_update_at)
SELECT 1, 1, NULL, m.id, v.batch, v.qty,
       CASE WHEN m.is_plate THEN round(v.qty * m.sheet_weight / 1000, 4) ELSE 0 END,
       CASE WHEN m.is_plate THEN v.qty ELSE 0 END,
       CASE WHEN m.is_plate THEN round(coalesce(m.unit_price,0) * m.sheet_weight / 1000, 4)
            ELSE coalesce(m.unit_price, 0) END, now()
FROM (VALUES
    ('MT-PL-Q235-2.0',   'B241105A', 120::numeric),
    ('MT-PL-SPCC-1.5',   'B241106B', 80::numeric),
    ('MT-PL-Q235-3.0',   'B241110A', 60::numeric),
    ('MT-PL-Q235-4.0',   'B241110B', 40::numeric),
    ('MT-PL-SPCC-1.2',   'B241108A', 150::numeric),
    ('MT-PL-SPCC-0.8',   'B241108B', 200::numeric),
    ('MT-PL-SUS304-1.5', 'B241109S', 25::numeric),
    ('MT-PL-AL5052-2.5', 'B241109A', 30::numeric),
    ('MT-SCREW-8M',      'B241107W', 5000::numeric),
    ('MT-SCREW-6M',      'B241107W', 8000::numeric),
    ('MT-NUT-8M',        'B241107W', 6000::numeric),
    ('MT-WASHER-8',      'B241107W', 12000::numeric),
    ('MT-HINGE-01',      'B241107H', 800::numeric),
    ('MT-PAINT-GY01',    'B241112P', 300::numeric),
    ('MT-PKG-CTN01',     'B241112C', 1500::numeric),
    ('MT-BUSH-01',       'B241105R', 1200::numeric)
) AS v(code, batch, qty)
JOIN t_material m ON m.tenant_id = 1 AND m.material_code = v.code
WHERE NOT EXISTS (SELECT 1 FROM t_stock s
                  WHERE s.tenant_id = 1 AND s.material_id = m.id AND s.warehouse_id = 1 AND s.batch_no = v.batch);

-- ---------------------------------------------------------------------
-- 8. 销售订单 + 明细（material_id 存产品 ID：1=钣金外壳A型，2=冲压支架B型）
-- ---------------------------------------------------------------------
INSERT INTO t_sales_order (tenant_id, order_no, customer_id, order_date, delivery_date,
                           total_amount, deposit_amount, remark, status, created_by,
                           created_at, updated_at, is_deleted)
SELECT 1, v.ono, c.id, v.odate, v.ddate, v.total, v.deposit, v.remark, v.status, 1, now(), now(), false
FROM (VALUES
    ('SO-20261110-002', 'C-007', DATE '2026-11-10', DATE '2026-11-25', 10400.00::numeric,  3000.00::numeric, '样件试制单',       1, 0),
    ('SO-20261111-001', 'C-003', DATE '2026-11-11', DATE '2026-11-20', 59200.00::numeric, 18000.00::numeric, '外壳+支架配套首单', 4, 1),
    ('SO-20261111-002', 'C-004', DATE '2026-11-11', DATE '2026-11-28', 70800.00::numeric, 21000.00::numeric, '新能源电池壳配套', 2, 2),
    ('SO-20261112-001', 'C-005', DATE '2026-11-12', DATE '2026-11-30', 30600.00::numeric,  9000.00::numeric, '家电钣金年框订单', 2, 3),
    ('SO-20261112-002', 'C-006', DATE '2026-11-12', DATE '2026-11-18', 30000.00::numeric, 15000.00::numeric, '轨交装备机箱（款到发货）', 5, 4)
) AS v(ono, ccode, odate, ddate, total, deposit, remark, status, seq)
JOIN t_customer c ON c.tenant_id = 1 AND c.customer_code = v.ccode
WHERE NOT EXISTS (SELECT 1 FROM t_sales_order o WHERE o.tenant_id = 1 AND o.order_no = v.ono);

INSERT INTO t_sales_order_item (order_id, material_id, material_spec, quantity, unit_price, amount, remark)
SELECT o.id, m.id, v.spec, v.qty, v.price, round(v.qty * v.price, 2), NULL
FROM (VALUES
    ('SO-20261110-002', 'MT-PL-Q235-2.0', '钣金外壳 A型 300×200×50',  20::numeric, 520::numeric),
    ('SO-20261111-001', 'MT-PL-Q235-2.0', '钣金外壳 A型 300×200×50',  80::numeric, 500::numeric),
    ('SO-20261111-001', 'MT-PL-SPCC-1.5', '冲压支架 B型 150×80×30',   60::numeric, 320::numeric),
    ('SO-20261111-002', 'MT-PL-Q235-2.0', '钣金外壳 A型 300×200×50', 120::numeric, 480::numeric),
    ('SO-20261111-002', 'MT-PL-SPCC-1.5', '冲压支架 B型 150×80×30',   40::numeric, 330::numeric),
    ('SO-20261112-001', 'MT-PL-Q235-2.0', '钣金外壳 A型 300×200×50',  60::numeric, 510::numeric),
    ('SO-20261112-002', 'MT-PL-SPCC-1.5', '冲压支架 B型 150×80×30',  100::numeric, 300::numeric)
) AS v(ono, mcode, spec, qty, price)
JOIN t_sales_order o ON o.tenant_id = 1 AND o.order_no = v.ono
JOIN t_material m ON m.tenant_id = 1 AND m.material_code = v.mcode
WHERE NOT EXISTS (SELECT 1 FROM t_sales_order_item i WHERE i.order_id = o.id AND i.material_id = m.id);

-- 送货单（对应「交付中」订单）
INSERT INTO t_delivery_note (tenant_id, note_no, sales_order_id, customer_id, delivery_date,
                             signed_by, signed_at, remark, status, created_by, created_at)
SELECT 1, 'SH202611110001', o.id, o.customer_id, DATE '2026-11-13',
       '李建国', DATE '2026-11-13' + TIME '14:20', '随车送货，客户已签收', 3, 1, now()
FROM t_sales_order o
WHERE o.tenant_id = 1 AND o.order_no = 'SO-20261111-001'
  AND NOT EXISTS (SELECT 1 FROM t_delivery_note n WHERE n.tenant_id = 1 AND n.note_no = 'SH202611110001');

INSERT INTO t_delivery_note_item (note_id, material_id, quantity, remark)
SELECT n.id, m.id, 80, '外壳A型首批'
FROM t_delivery_note n
JOIN t_material m ON m.tenant_id = 1 AND m.material_code = 'MT-PL-Q235-2.0'
WHERE n.tenant_id = 1 AND n.note_no = 'SH202611110001'
  AND NOT EXISTS (SELECT 1 FROM t_delivery_note_item i WHERE i.note_id = n.id AND i.material_id = m.id);

-- ---------------------------------------------------------------------
-- 9. 采购订单 + 明细（板材按吨采购，五金按件）
-- ---------------------------------------------------------------------
INSERT INTO t_purchase_order (tenant_id, order_no, supplier_id, order_date, expected_date,
                              total_amount, remark, status, created_by, created_at, updated_at, is_deleted)
SELECT 1, v.ono, s.id, v.odate, v.edate, v.total, v.remark, v.status, 1, now(), now(), false
FROM (VALUES
    ('PO-20261110-002', 'S-003', DATE '2026-11-10', DATE '2026-11-14', 33900.00::numeric, '3.0mm 冷轧板备料',   4),
    ('PO-20261111-001', 'S-004', DATE '2026-11-11', DATE '2026-11-15',   780.00::numeric, '五金标准件补货',     3),
    ('PO-20261112-002', 'S-005', DATE '2026-11-12', DATE '2026-11-18', 12600.00::numeric, '喷塑粉末涂料采购',   2)
) AS v(ono, scode, odate, edate, total, remark, status)
JOIN t_supplier s ON s.tenant_id = 1 AND s.supplier_code = v.scode
WHERE NOT EXISTS (SELECT 1 FROM t_purchase_order o WHERE o.tenant_id = 1 AND o.order_no = v.ono);

INSERT INTO t_purchase_order_item (order_id, material_id, quantity, unit_price, amount,
                                   quantity_ton, quantity_sheet, remark)
SELECT o.id, m.id, v.qty, v.price, round(v.qty * v.price, 2), v.ton, v.sheet, v.remark
FROM (VALUES
    ('PO-20261110-002', 'MT-PL-Q235-3.0', 6::numeric,    5600::numeric, 6::numeric,    57::numeric,  '按吨采购'),
    ('PO-20261110-002', 'MT-NUT-8M',      6000::numeric, 0.0500,        NULL,          NULL,         '随板配送'),
    ('PO-20261111-001', 'MT-SCREW-6M',    8000::numeric, 0.0300,        NULL,          NULL,         'M6 螺栓'),
    ('PO-20261111-001', 'MT-WASHER-8',    12000::numeric, 0.0200,       NULL,          NULL,         '垫圈'),
    ('PO-20261112-002', 'MT-PAINT-GY01',  300::numeric,   42.0000,       NULL,          NULL,         '喷塑辅料')
) AS v(ono, mcode, qty, price, ton, sheet, remark)
JOIN t_purchase_order o ON o.tenant_id = 1 AND o.order_no = v.ono
JOIN t_material m ON m.tenant_id = 1 AND m.material_code = v.mcode
WHERE NOT EXISTS (SELECT 1 FROM t_purchase_order_item i WHERE i.order_id = o.id AND i.material_id = m.id);

-- ---------------------------------------------------------------------
-- 10. 生产工单（覆盖待开工/生产中/待质检/完工四种状态）
-- ---------------------------------------------------------------------
INSERT INTO t_production_order (tenant_id, order_no, product_id, product_name_snapshot, plan_quantity,
                                finished_qty, defect_qty, rework_qty, plan_start_date, plan_end_date,
                                actual_start_at, actual_end_at, sales_order_id, priority, status, remark,
                                created_by, created_at, updated_at, is_deleted)
SELECT 1, v.ono, p.id, p.product_name, v.plan, v.finished, v.defect, 0, v.pstart, v.pend,
       v.astart, v.aend, so.id, v.priority, v.status, v.remark, 1, now(), now(), false
FROM (VALUES
    ('MO-20261112-001', 'PRD-001', 150::numeric, 150::numeric, 0::numeric, DATE '2026-11-12', DATE '2026-11-16',
     DATE '2026-11-12' + TIME '08:00', DATE '2026-11-13' + TIME '17:00', 'SO-20261111-001', 2, 5, '外壳首单已完工'),
    ('MO-20261112-002', 'PRD-002', 100::numeric,  45::numeric, 0::numeric, DATE '2026-11-12', DATE '2026-11-18',
     DATE '2026-11-12' + TIME '09:30', NULL, 'SO-20261111-001', 2, 2, '支架在产，折弯工序中'),
    ('MO-20261113-002', 'PRD-001',  60::numeric,   0::numeric, 0::numeric, DATE '2026-11-13', DATE '2026-11-22',
     NULL, NULL, 'SO-20261112-001', 3, 1, '家电年框新单待开工'),
    ('MO-20261113-003', 'PRD-002',  40::numeric,  40::numeric, 2::numeric, DATE '2026-11-12', DATE '2026-11-17',
     DATE '2026-11-12' + TIME '13:00', DATE '2026-11-13' + TIME '15:30', 'SO-20261111-002', 1, 4, '已完工待终检')
) AS v(ono, pcode, plan, finished, defect, pstart, pend, astart, aend, sono, priority, status, remark)
JOIN t_product p ON p.tenant_id = 1 AND p.product_code = v.pcode
LEFT JOIN t_sales_order so ON so.tenant_id = 1 AND so.order_no = v.sono
WHERE NOT EXISTS (SELECT 1 FROM t_production_order o WHERE o.tenant_id = 1 AND o.order_no = v.ono);

-- 派工任务：按产品默认工艺路线展开（与后端 OrderTaskExpansionService 同逻辑）
INSERT INTO t_order_task (tenant_id, order_id, process_id, process_name_snapshot, route_seq_no,
                          assignee_id, plan_quantity, finished_qty, defect_qty, status, remark,
                          created_at, updated_at, is_deleted)
SELECT o.tenant_id, o.id, ri.process_id, ri.process_name_snapshot, ri.seq_no,
       CASE WHEN ri.is_outsource THEN NULL ELSE 4 END,
       o.plan_quantity,
       CASE WHEN sc.done THEN o.plan_quantity ELSE 0 END,
       0,
       CASE WHEN sc.done THEN 4
            WHEN ri.seq_no <= sc.processing_seq THEN 2
            ELSE 1 END,
       NULL, now(), now(), false
FROM (VALUES
    ('MO-20261112-001', true,  9),
    ('MO-20261112-002', false, 2),
    ('MO-20261113-002', false, 0),
    ('MO-20261113-003', true,  9)
) AS sc(ono, done, processing_seq)
JOIN t_production_order o ON o.tenant_id = 1 AND o.order_no = sc.ono
JOIN t_process_route r ON r.tenant_id = o.tenant_id AND r.product_id = o.product_id AND r.is_default
JOIN t_process_route_item ri ON ri.route_id = r.id
WHERE NOT EXISTS (SELECT 1 FROM t_order_task t WHERE t.order_id = o.id AND t.route_seq_no = ri.seq_no);

-- 报工记录：仅对已完成的工序补报工，保证毛利报表有据可依
INSERT INTO t_order_report (tenant_id, order_id, task_id, reporter_id, team_id, finish_qty,
                            defect_qty, rework_qty, report_time, duration_min, remark,
                            created_at, updated_at, is_deleted)
SELECT t.tenant_id, t.order_id, t.id, 4, NULL, t.finished_qty, 0, 0,
       now() - interval '6 hour', 45, '工序完工报工', now(), now(), false
FROM t_order_task t
JOIN t_production_order o ON o.id = t.order_id
WHERE t.tenant_id = 1 AND t.status = 4 AND t.is_deleted = false
  AND o.order_no IN ('MO-20261112-001', 'MO-20261113-003')
  AND NOT EXISTS (SELECT 1 FROM t_order_report r WHERE r.task_id = t.id);

-- ---------------------------------------------------------------------
-- 11. 出入库单据（采购入库 / 工单领料）
-- ---------------------------------------------------------------------
INSERT INTO t_stock_in (tenant_id, doc_no, doc_type, ref_order_no, warehouse_id, in_date, remark,
                        status, created_by, created_at, updated_at, is_deleted)
SELECT 1, v.docno, v.dtype, v.refno, 1, v.idate::date, v.remark, 2, 1, now(), now(), false
FROM (VALUES
    ('RK202611100001', 'PURCHASE', 'PO-20261110-002', '2026-11-13', '3.0mm 冷轧板到货入库'),
    ('RK202611110001', 'PURCHASE', 'PO-20261111-001', '2026-11-13', '五金标准件到货入库')
) AS v(docno, dtype, refno, idate, remark)
WHERE NOT EXISTS (SELECT 1 FROM t_stock_in d WHERE d.tenant_id = 1 AND d.doc_no = v.docno);

INSERT INTO t_stock_in_item (stock_in_id, material_id, quantity, quantity_ton, quantity_sheet, batch_no,
                             unit_cost, location_id, remark, tenant_id, created_at, updated_at, is_deleted)
SELECT d.id, m.id, v.qty,
       CASE WHEN m.is_plate THEN round(v.qty * m.sheet_weight / 1000, 4) ELSE 0 END,
       CASE WHEN m.is_plate THEN v.qty ELSE 0 END,
       v.batch,
       CASE WHEN m.is_plate THEN round(m.unit_price * m.sheet_weight / 1000, 4) ELSE m.unit_price END,
       NULL, v.remark, 1, now(), now(), false
FROM (VALUES
    ('RK202611100001', 'MT-PL-Q235-3.0', 57::numeric,    'B241110A', '按吨到货折算57张'),
    ('RK202611110001', 'MT-SCREW-6M',    8000::numeric,  'B241107W', 'M6 螺栓'),
    ('RK202611110001', 'MT-WASHER-8',    12000::numeric, 'B241107W', '垫圈')
) AS v(docno, mcode, qty, batch, remark)
JOIN t_stock_in d ON d.tenant_id = 1 AND d.doc_no = v.docno
JOIN t_material m ON m.tenant_id = 1 AND m.material_code = v.mcode
WHERE NOT EXISTS (SELECT 1 FROM t_stock_in_item i WHERE i.stock_in_id = d.id AND i.material_id = m.id);

INSERT INTO t_stock_out (tenant_id, doc_no, doc_type, ref_order_no, warehouse_id, out_date, remark,
                         status, created_by, created_at, updated_at, is_deleted)
SELECT 1, v.docno, 'ISSUE', v.refno, 1, v.odate::date, v.remark, 2, 1, now(), now(), false
FROM (VALUES
    ('CK202611100001', 'MO-20261110-001', '2026-11-10', '外壳A型首单领料'),
    ('CK202611120001', 'MO-20261112-001', '2026-11-12', '外壳A型工单领料'),
    ('CK202611120002', 'MO-20261112-002', '2026-11-12', '支架B型工单领料'),
    ('CK202611130002', 'MO-20261113-003', '2026-11-13', '支架B型终检批领料')
) AS v(docno, refno, odate, remark)
WHERE NOT EXISTS (SELECT 1 FROM t_stock_out d WHERE d.tenant_id = 1 AND d.doc_no = v.docno);

-- 板材领料按「张 × 每张单价」计价：每张单价 = 吨价 × 单张kg ÷ 1000（unit_price 存的是吨价）
INSERT INTO t_stock_out_item (stock_out_id, material_id, remnant_id, quantity, batch_no, location_id,
                              unit_cost, remark, tenant_id, created_at, updated_at, is_deleted)
SELECT d.id, m.id, NULL, v.qty, v.batch, NULL,
       CASE WHEN m.is_plate THEN round(m.unit_price * m.sheet_weight / 1000, 4) ELSE m.unit_price END,
       v.remark, 1, now(), now(), false
FROM (VALUES
    ('CK202611100001', 'MT-PL-Q235-2.0', 26::numeric, 'B241105A', '外壳A型 50 件，含下料损耗'),
    ('CK202611120001', 'MT-PL-Q235-2.0', 78::numeric, 'B241105A', '外壳A型 150 件，含下料损耗'),
    ('CK202611120002', 'MT-PL-SPCC-1.5', 44::numeric, 'B241106B', '支架B型 100 件，含下料损耗'),
    ('CK202611130002', 'MT-PL-SPCC-1.5', 32::numeric, 'B241106B', '支架B型 40 件，含下料损耗')
) AS v(docno, mcode, qty, batch, remark)
JOIN t_stock_out d ON d.tenant_id = 1 AND d.doc_no = v.docno
JOIN t_material m ON m.tenant_id = 1 AND m.material_code = v.mcode
WHERE NOT EXISTS (SELECT 1 FROM t_stock_out_item i WHERE i.stock_out_id = d.id AND i.material_id = m.id);

-- 11.1 库存流水（t_stock_flow）：单据流水 + 期初建账
-- ★ R4 对平口径：SUM(t_stock_flow.quantity) 必须等于 SUM(t_stock.quantity)
--   （1）采购入库流水（正）（2）工单领料流水（负）（3）按期初建账补足差额
INSERT INTO t_stock_flow (tenant_id, warehouse_id, location_id, material_id, batch_no, biz_type, biz_id, biz_no,
                          quantity, unit_cost, operator_id, remark, created_at, updated_at, is_deleted)
SELECT d.tenant_id, d.warehouse_id, i.location_id, i.material_id, i.batch_no, 'STOCK_IN', d.id, d.doc_no,
       i.quantity, i.unit_cost, 1, '采购入库', d.created_at, now(), false
FROM t_stock_in d
JOIN t_stock_in_item i ON i.stock_in_id = d.id
WHERE d.tenant_id = 1 AND d.is_deleted = false
  AND NOT EXISTS (SELECT 1 FROM t_stock_flow f
                  WHERE f.tenant_id = 1 AND f.biz_type = 'STOCK_IN'
                    AND f.biz_id = d.id AND f.material_id = i.material_id);

INSERT INTO t_stock_flow (tenant_id, warehouse_id, location_id, material_id, batch_no, biz_type, biz_id, biz_no,
                          quantity, unit_cost, operator_id, remark, created_at, updated_at, is_deleted)
SELECT d.tenant_id, d.warehouse_id, i.location_id, i.material_id, i.batch_no, 'ISSUE', d.id, d.doc_no,
       -i.quantity, i.unit_cost, 1, '工单领料', d.created_at, now(), false
FROM t_stock_out d
JOIN t_stock_out_item i ON i.stock_out_id = d.id
WHERE d.tenant_id = 1 AND d.is_deleted = false AND d.status = 2
  AND NOT EXISTS (SELECT 1 FROM t_stock_flow f
                  WHERE f.tenant_id = 1 AND f.biz_type = 'ISSUE'
                    AND f.biz_id = d.id AND f.material_id = i.material_id);

-- 期初库存建账：按 (仓库, 物料, 批次) 补足「库存 − 已记流水」的差额，保证全局对平
INSERT INTO t_stock_flow (tenant_id, warehouse_id, location_id, material_id, batch_no, biz_type, biz_no,
                          quantity, unit_cost, operator_id, remark, created_at, updated_at, is_deleted)
SELECT s.tenant_id, s.warehouse_id, s.location_id, s.material_id, s.batch_no, 'OPENING', 'OPEN-20261101',
       s.quantity - COALESCE(f.q, 0), s.avg_unit_cost, 1, '期初库存建账',
       TIMESTAMP '2026-11-01 08:00:00', now(), false
FROM t_stock s
LEFT JOIN (
    SELECT warehouse_id, material_id, COALESCE(batch_no, '') AS bn, SUM(quantity) AS q
    FROM t_stock_flow
    WHERE tenant_id = 1 AND is_deleted = false
    GROUP BY warehouse_id, material_id, COALESCE(batch_no, '')
) f ON f.warehouse_id = s.warehouse_id AND f.material_id = s.material_id
   AND f.bn = COALESCE(s.batch_no, '')
WHERE s.tenant_id = 1
  AND NOT EXISTS (SELECT 1 FROM t_stock_flow x
                  WHERE x.tenant_id = 1 AND x.biz_type = 'OPENING'
                    AND x.warehouse_id = s.warehouse_id AND x.material_id = s.material_id
                    AND COALESCE(x.batch_no, '') = COALESCE(s.batch_no, ''))
  AND s.quantity - COALESCE(f.q, 0) <> 0;

-- ---------------------------------------------------------------------
-- 12. 外协：发料 → 回料 → 费用登记（对应工艺路线中的「喷塑外协」工序）
-- ---------------------------------------------------------------------
INSERT INTO t_outsourcing_issue (tenant_id, doc_no, order_id, supplier_id, issue_date, total_qty, remark,
                                 status, created_at, updated_at, is_deleted)
SELECT 1, 'WX202611120001', o.id, s.id, DATE '2026-11-12', 60, '外壳A型喷塑外协发料', 2, now(), now(), false
FROM t_production_order o
JOIN t_supplier s ON s.tenant_id = 1 AND s.supplier_code = 'S-005'
WHERE o.tenant_id = 1 AND o.order_no = 'MO-20261112-001'
  AND NOT EXISTS (SELECT 1 FROM t_outsourcing_issue d WHERE d.tenant_id = 1 AND d.doc_no = 'WX202611120001');

INSERT INTO t_outsourcing_issue_item (issue_id, material_id, quantity, unit_cost, amount, remark)
SELECT d.id, m.id, 60, 46.6878, round(60 * 46.6878, 2), '按半成品折料重发出'
FROM t_outsourcing_issue d
JOIN t_material m ON m.tenant_id = 1 AND m.material_code = 'MT-PL-Q235-2.0'
WHERE d.tenant_id = 1 AND d.doc_no = 'WX202611120001'
  AND NOT EXISTS (SELECT 1 FROM t_outsourcing_issue_item i WHERE i.issue_id = d.id AND i.material_id = m.id);

INSERT INTO t_outsourcing_return (tenant_id, doc_no, issue_id, order_id, supplier_id, return_date, total_qty,
                                  remark, status, created_at, updated_at, is_deleted)
SELECT 1, 'HL202611130001', d.id, d.order_id, d.supplier_id, DATE '2026-11-13', 60,
       '喷塑完成回厂，外观合格', 2, now(), now(), false
FROM t_outsourcing_issue d
WHERE d.tenant_id = 1 AND d.doc_no = 'WX202611120001'
  AND NOT EXISTS (SELECT 1 FROM t_outsourcing_return r WHERE r.tenant_id = 1 AND r.doc_no = 'HL202611130001');

INSERT INTO t_outsourcing_return_item (return_id, material_id, quantity, remark)
SELECT r.id, m.id, 60, '回料齐套'
FROM t_outsourcing_return r
JOIN t_material m ON m.tenant_id = 1 AND m.material_code = 'MT-PL-Q235-2.0'
WHERE r.tenant_id = 1 AND r.doc_no = 'HL202611130001'
  AND NOT EXISTS (SELECT 1 FROM t_outsourcing_return_item i WHERE i.return_id = r.id AND i.material_id = m.id);

INSERT INTO t_outsourcing_fee (tenant_id, fee_no, supplier_id, process_id, fee_date, total_amount,
                               settle_method, is_allocated, remark, created_at, updated_at, is_deleted)
SELECT 1, 'FY202611130001', s.id, p.id, DATE '2026-11-13', 3600.00, 'BY_QTY', true,
       '外壳A型喷塑加工费 60元/件', now(), now(), false
FROM t_supplier s
JOIN t_process p ON p.tenant_id = 1 AND p.process_code = 'P-COATING'
WHERE s.tenant_id = 1 AND s.supplier_code = 'S-005'
  AND NOT EXISTS (SELECT 1 FROM t_outsourcing_fee f WHERE f.tenant_id = 1 AND f.fee_no = 'FY202611130001');

-- 12.1 外协费用分摊到工单（毛利核算「外协加工费」维度取自此表；与 is_allocated 标记保持一致）
INSERT INTO t_outsourcing_fee_allocation (tenant_id, fee_id, order_id, ratio, amount, created_at)
SELECT 1, f.id, o.id, 1.000000, f.total_amount, now()
FROM t_outsourcing_fee f
JOIN t_production_order o ON o.tenant_id = 1 AND o.order_no = 'MO-20261112-001'
WHERE f.tenant_id = 1 AND f.fee_no = 'FY202611130001'
  AND NOT EXISTS (SELECT 1 FROM t_outsourcing_fee_allocation a
                  WHERE a.tenant_id = 1 AND a.fee_id = f.id AND a.order_id = o.id);


-- ---------------------------------------------------------------------
-- 13. 余料台账 + 废料登记
-- ---------------------------------------------------------------------
INSERT INTO t_remnant (tenant_id, remnant_no, source_order_id, material_id, material_grade, thickness_mm,
                       width_mm, length_mm, weight_kg, warehouse_id, location_id, status, is_auto_gen,
                       used_by_out_id, remark, created_at, updated_at, is_deleted)
SELECT 1, v.rno, o.id, m.id, m.material_grade, m.thickness_mm, v.w, v.l,
       round(v.w * v.l * m.thickness_mm * m.density / 1000000, 4), 3, NULL, v.status, v.auto, NULL, v.remark,
       now(), now(), false
FROM (VALUES
    ('YL202611120001', 'MO-20261112-001', 'MT-PL-Q235-2.0', 1220.00::numeric, 1450.00::numeric, 1, true,  '激光切割下料余料'),
    ('YL202611120002', 'MO-20261112-001', 'MT-PL-Q235-2.0',  860.00::numeric,  980.00::numeric, 1, true,  '折弯边角余料'),
    ('YL202611120003', 'MO-20261112-002', 'MT-PL-SPCC-1.5',  700.00::numeric, 1200.00::numeric, 1, true,  '冲压搭边余料'),
    ('YL202611130001', 'MO-20261112-002', 'MT-PL-SPCC-1.5',  500.00::numeric,  620.00::numeric, 3, false, '锈蚀报废')
) AS v(rno, ono, mcode, w, l, status, auto, remark)
LEFT JOIN t_production_order o ON o.tenant_id = 1 AND o.order_no = v.ono
JOIN t_material m ON m.tenant_id = 1 AND m.material_code = v.mcode
WHERE NOT EXISTS (SELECT 1 FROM t_remnant r WHERE r.tenant_id = 1 AND r.remnant_no = v.rno);

INSERT INTO t_waste (tenant_id, waste_no, order_id, material_id, remnant_id, reason, quantity, weight_kg,
                     remark, created_by, created_at, updated_at, is_deleted)
SELECT 1, 'FL202611120001', o.id, m.id, NULL, '边角料回收', 35, 27.3500, '废钢回收称重', 1, now(), now(), false
FROM t_production_order o
JOIN t_material m ON m.tenant_id = 1 AND m.material_code = 'MT-PL-Q235-2.0'
WHERE o.tenant_id = 1 AND o.order_no = 'MO-20261112-001'
  AND NOT EXISTS (SELECT 1 FROM t_waste w WHERE w.tenant_id = 1 AND w.waste_no = 'FL202611120001');

-- ---------------------------------------------------------------------
-- 14. 质检单 + 不良记录
-- ---------------------------------------------------------------------
INSERT INTO t_qc_order (tenant_id, qc_no, order_id, qc_type, sample_qty, pass_qty, defect_qty,
                        inspector_id, qc_time, result, remark, created_at, updated_at, is_deleted)
SELECT 1, v.qcno, o.id, v.qctype, v.sample, v.pass, v.defect, 1, v.qctime::timestamp, v.result, v.remark,
       now(), now(), false
FROM (VALUES
    ('QC-20261112-001', 'MO-20261112-001', 'FINAL',   30::numeric, 30::numeric, 0::numeric, '2026-11-13 16:00', 1, '外壳首单终检合格'),
    ('QC-20261112-002', 'MO-20261112-002', 'PATROL',   8::numeric,  8::numeric, 0::numeric, '2026-11-13 10:00', 1, '支架冲压巡检正常'),
    ('QC-20261113-003', 'MO-20261113-003', 'FINAL',   10::numeric,  8::numeric, 2::numeric, '2026-11-13 15:40', 2, '支架B型终检不合格：尺寸超差+表面划伤')
) AS v(qcno, ono, qctype, sample, pass, defect, qctime, result, remark)
JOIN t_production_order o ON o.tenant_id = 1 AND o.order_no = v.ono
WHERE NOT EXISTS (SELECT 1 FROM t_qc_order q WHERE q.tenant_id = 1 AND q.qc_no = v.qcno);

INSERT INTO t_defect_record (tenant_id, qc_order_id, order_id, defect_reason_id, defect_desc, defect_qty,
                             image_urls, reporter_id, report_time, batch_no, sn_code, created_at, updated_at, is_deleted)
SELECT 1, q.id, o.id, d.id, v.descr, v.qty, NULL, 1, v.rtime::timestamp, NULL, NULL, now(), now(), false
FROM (VALUES
    ('MO-20261113-003', 'DR-01', '折弯后孔位间距 12.6mm，超差 0.6mm', 1::numeric, '2026-11-13 15:35'),
    ('MO-20261113-003', 'DR-02', '表面运输划伤长约 40mm',            1::numeric, '2026-11-13 15:38')
) AS v(ono, drcode, descr, qty, rtime)
JOIN t_production_order o ON o.tenant_id = 1 AND o.order_no = v.ono
JOIN t_defect_reason d ON d.tenant_id = 1 AND d.code = v.drcode
LEFT JOIN t_qc_order q ON q.tenant_id = 1 AND q.order_id = o.id AND q.qc_no = 'QC-20261113-003'
WHERE NOT EXISTS (SELECT 1 FROM t_defect_record r
                  WHERE r.tenant_id = 1 AND r.order_id = o.id AND r.defect_desc = v.descr);

-- ---------------------------------------------------------------------
-- 15. 库存盘点单
-- ---------------------------------------------------------------------
INSERT INTO t_stock_check (tenant_id, check_no, warehouse_id, check_date, status, created_at)
SELECT 1, 'SC-202611120001', 1, DATE '2026-11-12', 2, now()
WHERE NOT EXISTS (SELECT 1 FROM t_stock_check c WHERE c.tenant_id = 1 AND c.check_no = 'SC-202611120001');

INSERT INTO t_stock_check_item (check_id, material_id, system_qty, actual_qty, diff_qty)
SELECT c.id, m.id, v.sysq, v.actq, v.actq - v.sysq
FROM (VALUES
    ('MT-PL-Q235-2.0', 120::numeric, 118::numeric),
    ('MT-PL-SPCC-1.5',  80::numeric,  80::numeric),
    ('MT-SCREW-8M',   5000::numeric, 5000::numeric)
) AS v(mcode, sysq, actq)
JOIN t_stock_check c ON c.tenant_id = 1 AND c.check_no = 'SC-202611120001'
JOIN t_material m ON m.tenant_id = 1 AND m.material_code = v.mcode
WHERE NOT EXISTS (SELECT 1 FROM t_stock_check_item i WHERE i.check_id = c.id AND i.material_id = m.id);

-- ---------------------------------------------------------------------
-- 16. 制造费用 + 计件工资（毛利报表数据来源）
-- ---------------------------------------------------------------------
INSERT INTO t_mfg_overhead (tenant_id, period, category, amount, allocate_rule, remark,
                            created_at, updated_at, is_deleted)
SELECT 1, v.period, v.category, v.amount, v.rule, v.remark, now(), now(), false
FROM (VALUES
    ('2026-11', 'ELECTRICITY', 12800.00::numeric, 'HOUR',  '冲压/折弯设备电费'),
    ('2026-11', 'WATER',        1600.00::numeric, 'QTY',   '生产用水'),
    ('2026-11', 'RENT',        25000.00::numeric, 'EQUAL', '厂房租赁分摊'),
    ('2026-11', 'OTHER',        3200.00::numeric, 'EQUAL', '刀具与耗材')
) AS v(period, category, amount, rule, remark)
WHERE NOT EXISTS (SELECT 1 FROM t_mfg_overhead o
                  WHERE o.tenant_id = 1 AND o.period = v.period AND o.category = v.category);

-- 16.1 制造费用分摊到工单（毛利核算「制造费用」维度取自此表）
INSERT INTO t_mfg_overhead_alloc (tenant_id, overhead_id, order_id, basis_value, ratio, amount)
SELECT 1, oh.id, o.id, v.basis, v.ratio, v.amount
FROM (VALUES
    ('ELECTRICITY', 'MO-20261110-001',  32::numeric, 0.0104::numeric,  900.00::numeric),
    ('ELECTRICITY', 'MO-20261112-001', 150::numeric, 0.0302::numeric, 2600.00::numeric),
    ('ELECTRICITY', 'MO-20261112-002', 100::numeric, 0.0174::numeric, 1500.00::numeric),
    ('ELECTRICITY', 'MO-20261113-003',  40::numeric, 0.0072::numeric,  620.00::numeric),
    ('RENT',        'MO-20261110-001',  32::numeric, 0.1000::numeric, 1500.00::numeric),
    ('RENT',        'MO-20261112-001', 150::numeric, 0.2000::numeric, 3000.00::numeric),
    ('RENT',        'MO-20261112-002', 100::numeric, 0.1333::numeric, 2000.00::numeric),
    ('RENT',        'MO-20261113-003',  40::numeric, 0.0533::numeric,  800.00::numeric)
) AS v(cat, ono, basis, ratio, amount)
JOIN t_mfg_overhead oh ON oh.tenant_id = 1 AND oh.period = '2026-11'
                      AND oh.category = v.cat AND oh.is_deleted = false
JOIN t_production_order o ON o.tenant_id = 1 AND o.order_no = v.ono
WHERE NOT EXISTS (SELECT 1 FROM t_mfg_overhead_alloc a
                  WHERE a.tenant_id = 1 AND a.overhead_id = oh.id AND a.order_id = o.id);

INSERT INTO t_wage_record (tenant_id, period, user_id, order_id, process_id, finish_qty, unit_price, amount, remark)
SELECT 1, '2026-11', 4, t.order_id, t.process_id, t.finished_qty, p.unit_price,
       round(t.finished_qty * p.unit_price, 2), '工序完工计件'
FROM t_order_task t
JOIN t_process p ON p.id = t.process_id
JOIN t_production_order o ON o.id = t.order_id
WHERE t.tenant_id = 1 AND t.status = 4 AND t.is_deleted = false
  AND o.order_no IN ('MO-20261112-001', 'MO-20261113-003')
  AND p.is_outsource = false
  AND NOT EXISTS (SELECT 1 FROM t_wage_record w
                  WHERE w.tenant_id = 1 AND w.period = '2026-11' AND w.user_id = 4
                    AND w.order_id = t.order_id AND w.process_id = t.process_id);

-- ---------------------------------------------------------------------
-- 17. 工单成本快照（毛利报表 / 下钻的数据来源）
--     口径与 OrderCostService.calcAndSave 完全一致；POST /order-cost/recalc-all 重算结果应与之相同。
--     按 order_no 关联而非硬编码 order_id：demo 工单通过 JOIN 插入，自增 ID 不保证与 VALUES 顺序一致。
-- ---------------------------------------------------------------------
INSERT INTO t_order_cost (
    tenant_id, order_id, material_cost, outsource_cost, labor_cost, mfg_overhead,
    total_cost, revenue, gross_profit, gross_profit_rate, calc_time
)
SELECT 1, o.id, v.mc, v.oc, v.lc, v.oh, v.total, v.rev, v.gp, v.rate, now()
FROM (VALUES
    ('MO-20261112-001', 20905.44::numeric, 3600.00::numeric, 1200.00::numeric, 5600.00::numeric, 31305.44::numeric, 40000.00::numeric, 8694.56::numeric, 0.2174::numeric),
    ('MO-20261112-002',  6363.12,            0.00,                0.00,             3500.00,              9863.12,           14400.00,           4536.88,            0.3151),
    ('MO-20261113-002',     0.00,            0.00,                0.00,                0.00,                 0.00,               0.00,              0.00,              0.0000),
    ('MO-20261113-003',  4672.32,            0.00,              168.00,             1420.00,              6260.32,           13200.00,           6939.68,            0.5257)
) AS v(ono, mc, oc, lc, oh, total, rev, gp, rate)
JOIN t_production_order o ON o.tenant_id = 1 AND o.order_no = v.ono
WHERE NOT EXISTS (SELECT 1 FROM t_order_cost c WHERE c.tenant_id = 1 AND c.order_id = o.id);

COMMIT;
