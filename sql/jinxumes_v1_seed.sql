-- ============================================================================
-- 金序 MES V1.0 - 演示数据初始化（PostgreSQL）
-- 覆盖 Demo 链路：租户 → 用户 → 行业包 → 功能开关 → 物料（板材）→ 工单
--   → 余料自动生成 → 外协费用 → 毛利核算
-- ============================================================================

-- ---------- 租户 ----------
INSERT INTO t_tenant (tenant_code, tenant_name, saas_mode, industry_package, contact_name, status)
VALUES ('metal_demo', '金序演示钣金加工厂', FALSE, 'METAL_SHEET', '张三', 1);
-- 拿到刚插入的 id: 后续用 1

-- ---------- 行业包 + 功能开关 ----------
INSERT INTO t_industry_package (package_code, package_name, version, enabled) VALUES
('METAL_SHEET', '五金钣金加工行业包', '1.0', TRUE),
('MOTOR_PARTS', '摩配行业包（预埋）', '2.0', TRUE);

INSERT INTO t_package_feature (package_code, feature_code, feature_name, default_on, description, menu_route) VALUES
('METAL_SHEET', 'PLATE_MATERIAL',   '板材管理',   TRUE, '原生板材物料模型，吨/张自动换算',    '/material/plate'),
('METAL_SHEET', 'REMNANT_LEDGER',   '余料台账',   TRUE, '下料自动生成余料，支持领用转移查询',  '/remnant'),
('METAL_SHEET', 'OUTSOURCING_MGMT', '外协管理',   TRUE, '发料回料登记',                         '/outsourcing'),
('METAL_SHEET', 'OUTSOURCING_FEE',  '外协费用',   TRUE, '外协加工费登记+自动按工单分摊',        '/outsourcing/fee'),
('METAL_SHEET', 'MOLD_MGMT',        '模具管理',   TRUE, '冲次计数/预警/领用归还/维修保养',      '/mold'),
('METAL_SHEET', 'COST_MANAGEMENT',  '成本管理',   TRUE, '工单归集+制造费用分摊+毛利报表',       '/cost'),
('METAL_SHEET', 'AI_ASSISTANT',     '智能助手',   FALSE, '可选：生产问答 Agent',                 '/ai');

-- ---------- 菜单 ----------
INSERT INTO t_menu (parent_id, menu_code, menu_name, route_path, component_path, icon, sort_order, feature_code) VALUES
(0, 'dashboard',     '首页概览',     'dashboard',     'views/dashboard/Dashboard', 'HomeFilled',  1, NULL),
(0, 'sales',         '销售管理',     'sales',         NULL,                         'ShoppingCart', 2, NULL),
(0, 'purchase',      '采购管理',     'purchase',      NULL,                         'Goods',       3, NULL),
(0, 'production',    '生产管理',     'production',    NULL,                         'Tools',       4, NULL),
(0, 'outsourcing',   '外协管理',     'outsourcing',   NULL,                         'Connection',  5, 'OUTSOURCING_MGMT'),
(0, 'inventory',     '库存管理',     'inventory',     NULL,                         'Box',         6, NULL),
(0, 'mold',          '模具管理',     'mold',          NULL,                         'Cpu',         7, 'MOLD_MGMT'),
(0, 'quality',       '质量管理',     'quality',       NULL,                         'CircleCheck', 8, NULL),
(0, 'cost',          '成本管理',     'cost',          NULL,                         'Wallet',      9, 'COST_MANAGEMENT'),
(0, 'wage',          '绩效工资',     'wage',          NULL,                         'Money',       10, NULL),
(0, 'reports',       '报表中心',     'reports',       NULL,                         'DataAnalysis',11, NULL),
(0, 'settings',      '系统设置',     'settings',      NULL,                         'Setting',     99, NULL);

INSERT INTO t_menu (parent_id, menu_code, menu_name, route_path, component_path, icon, sort_order) VALUES
-- 销售
(2, 'sales-order',    '销售订单',    'order',      'views/sales/SalesOrder',      NULL, 1),
(2, 'sales-delivery', '送货单',      'delivery',   'views/sales/DeliveryNote',    NULL, 2),
(2, 'sales-customer', '客户档案',    'customer',   'views/sales/Customer',        NULL, 3),
-- 采购
(3, 'purchase-order',   '采购订单',   'order',      'views/purchase/PurchaseOrder',   NULL, 1),
(3, 'purchase-receipt', '采购入库',   'receipt',    'views/purchase/PurchaseReceipt', NULL, 2),
(3, 'purchase-supplier','供应商档案', 'supplier',   'views/purchase/Supplier',        NULL, 3),
-- 生产
(4, 'production-order', '工单列表',   'order',      'views/order/ProductionOrder',   NULL, 1),
(4, 'production-bom',    'BOM档案',    'bom',        'views/production/Bom',          NULL, 2),
(4, 'production-task',  '派工任务',   'task',       'views/production/OrderTask',    NULL, 3),
(4, 'production-report', '报工记录',   'report',     'views/production/OrderReport',  NULL, 4),
-- 外协
(5, 'outsourcing-issue',   '发料单',     'issue',   'views/outsourcing/Issue',      NULL, 1),
(5, 'outsourcing-return',  '回料单',     'return',  'views/outsourcing/Return',     NULL, 2),
(5, 'outsourcing-fee',     '费用登记',   'fee',     'views/outsourcing/Fee',        NULL, 3),
-- 库存（★ 含余料台账）
(6, 'inventory-material', '物料档案',   'material',     'views/material/MaterialList',  NULL, 1),
(6, 'inventory-stock',    '实时库存',   'stock',        'views/inventory/Stock',        NULL, 2),
(6, 'inventory-in',      '入库单',     'stock-in',     'views/inventory/StockIn',     NULL, 3),
(6, 'inventory-out',     '领料单',     'stock-out',    'views/inventory/StockOut',    NULL, 4),
(6, 'inventory-remnant', '★ 余料台账', 'remnant',      'views/remnant/RemnantList',   NULL, 5),
(6, 'inventory-waste',   '废料登记',   'waste',        'views/inventory/Waste',       NULL, 6),
(6, 'inventory-check',   '库存盘点',   'check',        'views/inventory/StockCheck',  NULL, 7),
(6, 'inventory-flow',    '库存流水',   'stock-flow',   'views/inventory/StockFlow',   NULL, 6),
-- 模具
(7, 'mold-list',    '模具档案',   'list',   'views/mold/MoldList',   NULL, 1),
(7, 'mold-usage',   '领用归还',   'usage',  'views/mold/MoldUsage',  NULL, 2),
(7, 'mold-repair',  '修模记录',   'repair', 'views/mold/MoldRepair', NULL, 3),
-- 质量
(8, 'qc-order',       '质检单',       'qc',     'views/quality/QCOrder',       NULL, 1),
(8, 'defect-record',  '不良记录',     'defect', 'views/quality/Defect',        NULL, 2),
-- 成本（★ 核心）
(9, 'cost-gross-profit', '★ 工单毛利', 'gross-profit', 'views/cost/GrossProfitReport', NULL, 1),
(9, 'cost-overhead',    '制造费用',    'overhead',     'views/cost/MfgOverhead',       NULL, 2),
-- 系统设置
(12, 'user-mgmt',    '用户管理',     'user',     'views/settings/User',     NULL, 1),
(12, 'role-mgmt',    '角色权限',     'role',     'views/settings/Role',     NULL, 2),
(12, 'industry-pkg', '★ 行业包配置', 'package',  'views/settings/IndustryPackage', NULL, 3);

-- ---------- 用户 ----------
-- 密码 demo = 明文 '123456'（演示环境临时简化；生产环境用 BCrypt）
INSERT INTO t_user (tenant_id, username, password_hash, real_name, phone, role_type, status)
VALUES
(1, 'admin',   '123456', '系统管理员', '13800000001', 'ADMIN',   1),
(1, 'demo',    '123456', '跟单小刘',   '13800000002', 'INTERNAL',1),
(1, 'wareho',  '123456', '仓库老王',   '13800000003', 'WAREHOUSE',1),
(1, 'worker1', '123456', '车间工人甲', '13800000004', 'WORKER',  1),
(1, 'boss',    '123456', '老板张总',   '13800000005', 'BOSS',    1);

-- ---------- 基础数据（1 号租户） ----------
INSERT INTO t_warehouse (tenant_id, warehouse_code, warehouse_name, warehouse_type) VALUES
(1, 'WH-RM', '原材料仓',  'RAW'),
(1, 'WH-FG', '成品仓',    'FG'),
(1, 'WH-WS', '废料/余料仓','WASTE');

INSERT INTO t_customer (tenant_id, customer_code, customer_name, contact_name, contact_phone, settle_method) VALUES
(1, 'C-001', '重庆某某机械有限公司', '李经理', '13900001111', 'DA30'),
(1, 'C-002', '四川某某汽配厂',       '王总',   '13900002222', 'DA60');

INSERT INTO t_supplier (tenant_id, supplier_code, supplier_name, contact_name, contact_phone, supply_type) VALUES
(1, 'S-001', '重庆某钢铁贸易公司', '赵经理', '13700003333', 'RAW_MATERIAL'),
(1, 'S-002', '某某电镀厂（外协）',   '陈总',   '13700004444', 'OUTSOURCING');

INSERT INTO t_process (tenant_id, process_code, process_name, unit_price, standard_time, is_outsource) VALUES
(1, 'P-LASER',  '激光切割',   0.80,  2.0, FALSE),
(1, 'P-PUNCH',  '冲压',       1.20,  1.5, FALSE),
(1, 'P-BEND',   '折弯',       1.00,  1.2, FALSE),
(1, 'P-WELD',   '焊接',       2.00,  3.0, FALSE),
(1, 'P-PLATE',  '电镀外协',   2.50,  0,   TRUE),
(1, 'P-COATING','喷塑外协',   3.00,  0,   TRUE);

-- ---------- ★ 板材物料（核心差异化） ----------
-- Q235 2.0mm 1220×2440 钢板
INSERT INTO t_material (
    tenant_id, material_code, material_name, spec, unit, purchase_unit, safety_stock,
    is_plate, material_grade, thickness_mm, width_mm, length_mm, density,
    sheet_weight, ton_to_sheet, unit_price
) VALUES (
    1, 'MT-PL-Q235-2.0', 'Q235 冷轧钢板', '2.0×1220×2440', 'PCS', 'TON', 5,
    TRUE, 'Q235', 2.0, 1220, 2440, 7.85,
    -- 单张重量 = 2.0*1220*2440*7.85/1e6 = 46.73576 ≈ 46.736 kg
    46.736,
    -- 1吨 ≈ 1000/46.73576 ≈ 21.40 张
    21.40,
    5800.00  -- 参考价 5800 元/吨
);
-- 再插一个：SPCC 1.5mm 1000×2000
INSERT INTO t_material (
    tenant_id, material_code, material_name, spec, unit, purchase_unit, safety_stock,
    is_plate, material_grade, thickness_mm, width_mm, length_mm, density,
    sheet_weight, ton_to_sheet, unit_price
) VALUES (
    1, 'MT-PL-SPCC-1.5', 'SPCC 冷轧薄板', '1.5×1000×2000', 'PCS', 'TON', 3,
    TRUE, 'SPCC', 1.5, 1000, 2000, 7.85,
    23.55,
    42.46,
    6200.00
);
-- 普通物料
INSERT INTO t_material (tenant_id, material_code, material_name, unit, safety_stock, is_plate, unit_price) VALUES
(1, 'MT-SCREW-8M', 'M8 螺栓', 'PCS', 1000, FALSE, 0.05),
(1, 'MT-BUSH-01',  '橡胶衬套','PCS',  500, FALSE, 2.50);

-- ★ 非板材半成品（外协发料/回料 Demo 用；列顺序与板材物料 INSERT 对齐）
INSERT INTO t_material (
    tenant_id, material_code, material_name, spec, unit, purchase_unit, safety_stock,
    is_plate, material_grade, thickness_mm, width_mm, length_mm, density,
    sheet_weight, ton_to_sheet, unit_price
) VALUES (
    1, 'SF-001', '底板半成品', '200×150×2.0', '件', NULL, 0,
    FALSE, 'Q235', 2.0, 150, 200, 7.85,
    NULL, NULL, 8.5
);

-- ---------- 产品 ----------
INSERT INTO t_product (tenant_id, product_code, product_name, spec, unit) VALUES
(1, 'PRD-001', '钣金外壳 A型', '300×200×50', 'PCS'),
(1, 'PRD-002', '冲压支架 B型', '150×80',     'PCS');

-- ---------- ★ BOM（外协「按重量分摊」的真实重量来源） ----------
-- 单件板材耗用：PRD-001 用 1 张 Q235(46.736kg)，PRD-002 用 1 张 SPCC(23.55kg)
INSERT INTO t_bom (tenant_id, product_id, parent_bom_id, material_id, quantity, scrap_rate, remark) VALUES
(1, 1, NULL, 1, 1.0000, 0.0000, '钣金外壳A型：Q235 2.0×1220×2440 一张'),
(1, 1, NULL, 3, 8.0000, 0.0000, '钣金外壳A型：M8 螺栓'),
(1, 2, NULL, 2, 1.0000, 0.0000, '冲压支架B型：SPCC 1.5×1000×2000 一张'),
(1, 2, NULL, 4, 4.0000, 0.0000, '冲压支架B型：橡胶衬套');

-- ---------- ★ 销售订单 → 工单（Demo 链路核心） ----------
-- 注：t_sales_order_item 无 product_id 列，收入折算按 material_id 与工单 product_id 匹配
--     （本演示库中 t_material.id 与 t_product.id 恰好一一对应：1↔1，2↔2）
INSERT INTO t_sales_order (tenant_id, order_no, customer_id, order_date, delivery_date, total_amount, deposit_amount, status, created_by) VALUES
(1, 'SO-20261110-001', 1, '2026-11-10', '2026-11-20', 25000.00, 5000.00, 2, 1),
(1, 'SO-20261110-002', 2, '2026-11-10', '2026-11-25',  8000.00, 2000.00, 2, 1);

INSERT INTO t_sales_order_item (order_id, material_id, material_spec, quantity, unit_price, amount) VALUES
(1, 1, '钣金外壳 A型 300×200×50',  50.0, 500.00, 25000.00),
(2, 2, '冲压支架 B型 150×80',     100.0,  80.00,  8000.00);

INSERT INTO t_production_order (
    tenant_id, order_no, product_id, product_name_snapshot,
    plan_quantity, finished_qty, defect_qty,
    plan_start_date, plan_end_date, sales_order_id, priority, status, remark, created_by
) VALUES
(1, 'MO-20261110-001', 1, '钣金外壳 A型',
    50.0, 30.0, 1.0,
    '2026-11-10', '2026-11-18', 1, 3, 5, 'Demo 演示工单（已完工）', 1),
(1, 'MO-20261110-002', 2, '冲压支架 B型',
    100.0, 60.0, 0.0,
    '2026-11-10', '2026-11-25', 2, 3, 2, 'Demo 演示工单（生产中）', 1);

-- ---------- ★ 板材入库（吨/张自动换算 → 实时库存） ----------
-- 口径：quantity = quantity_sheet = 张数；quantity_ton = 吨；unit_cost = 元/张
--   Q235：5800 元/吨 × 0.046736 吨/张 = 271.0688 元/张；20 张 → 0.9346 吨
--   SPCC：6200 元/吨 × 0.023550 吨/张 = 146.0100 元/张；10 张 → 0.2355 吨
INSERT INTO t_stock_in (tenant_id, doc_no, doc_type, ref_order_no, warehouse_id, in_date, remark, status, created_by) VALUES
(1, 'RK202611100001', 'PURCHASE', 'PO-20261108-001', 1, '2026-11-08', 'Q235/SPCC 板材采购入库', 2, 1);

INSERT INTO t_stock_in_item (tenant_id, stock_in_id, material_id, quantity, quantity_ton, quantity_sheet, batch_no, unit_cost, remark) VALUES
(1, 1, 1, 20.0000, 0.9346, 20.0000, 'B-Q235-20261108', 271.0688, 'Q235 2.0×1220×2440 共 20 张'),
(1, 1, 2, 10.0000, 0.2355, 10.0000, 'B-SPCC-20261108', 146.0100, 'SPCC 1.5×1000×2000 共 10 张'),
(1, 1, 5, 200.0000, NULL, NULL, 'B-SF-20261108', 8.5000, '底板半成品期初入库 200 件（非板材，吨/张列为 NULL）');

-- 实时库存 = 入库 20/10 张 − 领料出库 3/5 张 = 17/5 张（口径：quantity = quantity_sheet = 张数）
--   Q235：17 张 → 17×0.046736 = 0.7945 吨
--   SPCC： 5 张 →  5×0.023550 = 0.1178 吨
INSERT INTO t_stock (tenant_id, warehouse_id, location_id, material_id, batch_no, quantity, quantity_ton, quantity_sheet, avg_unit_cost) VALUES
(1, 1, NULL, 1, 'B-Q235-20261108', 17.0000, 0.7945, 17.0000, 271.0688),
(1, 1, NULL, 2, 'B-SPCC-20261108',  5.0000, 0.1178,  5.0000, 146.0100),
-- 材料 5（非板材半成品）：198 = 200(入库) − 100(发料) + 98(回料) − 100(发料) + 100(回料)
(1, 1, NULL, 5, 'B-SF-20261108', 198.0000, NULL, NULL, 8.5000);

-- ---------- ★ 领料出库（材料成本的真实来源：ref_order_no 关联工单号） ----------
INSERT INTO t_stock_out (tenant_id, doc_no, doc_type, ref_order_no, warehouse_id, out_date, remark, status, created_by) VALUES
(1, 'CK202611100001', 'ISSUE', 'MO-20261110-001', 1, '2026-11-10', 'MO-20261110-001 领料', 2, 1),
(1, 'CK202611100002', 'ISSUE', 'MO-20261110-002', 1, '2026-11-10', 'MO-20261110-002 领料', 2, 1);

INSERT INTO t_stock_out_item (tenant_id, stock_out_id, material_id, quantity, batch_no, unit_cost, remark) VALUES
(1, 1, 1, 3.0000, 'B-Q235-20261108', 271.0688, 'Q235 板材 3 张 → 813.21 元'),
(1, 2, 2, 5.0000, 'B-SPCC-20261108', 146.0100, 'SPCC 薄板 5 张 → 730.05 元');

-- ---------- ★ 库存流水（R4 红线：任一 stock 变动必有流水；与 t_stock 逐字段对平） ----------
-- 对平口径：SUM(quantity) = 17 / 5；SUM(quantity_ton) = 0.7945 / 0.1178
--   材料1：+20.0000（入库）− 3.0000（领料）= 17.0000 张；吨 0.9346 − 0.1401 = 0.7945
--   材料2：+10.0000（入库）− 5.0000（领料）=  5.0000 张；吨 0.2355 − 0.1177 = 0.1178
INSERT INTO t_stock_flow (tenant_id, warehouse_id, location_id, material_id, batch_no, biz_type, biz_id, biz_no, quantity, quantity_ton, quantity_sheet, before_qty, after_qty, unit_cost, operator_id, remark) VALUES
(1, 1, NULL, 1, 'B-Q235-20261108', 'STOCK_IN', 1, 'RK202611100001',  20.0000,  0.9346,  20.0000,  0.0000, 20.0000, 271.0688, 1, '采购入库'),
(1, 1, NULL, 1, 'B-Q235-20261108', 'ISSUE',    1, 'CK202611100001',  -3.0000, -0.1401,  -3.0000, 20.0000, 17.0000, 271.0688, 1, 'MO-20261110-001 领料'),
(1, 1, NULL, 2, 'B-SPCC-20261108', 'STOCK_IN', 1, 'RK202611100001',  10.0000,  0.2355,  10.0000,  0.0000, 10.0000, 146.0100, 1, '采购入库'),
(1, 1, NULL, 2, 'B-SPCC-20261108', 'ISSUE',    2, 'CK202611100002',  -5.0000, -0.1177,  -5.0000, 10.0000,  5.0000, 146.0100, 1, 'MO-20261110-002 领料'),
-- 材料 5（非板材半成品）外协发料/回料流水：按 material_id 分组 SUM(quantity)=198，且 after−before==quantity
(1, 1, NULL, 5, 'B-SF-20261108', 'STOCK_IN',   1, 'RK202611100001',  200.0000, NULL, NULL,   0.0000, 200.0000, 8.5000, 1, '底板半成品期初入库'),
(1, 1, NULL, 5, 'B-SF-20261108', 'OS_SEND',    1, 'FL202611100001', -100.0000, NULL, NULL, 200.0000, 100.0000, 8.5000, 1, 'MO-20261110-001 外协发料'),
(1, 1, NULL, 5, 'B-SF-20261108', 'OS_RECEIVE', 1, 'HL202611100001',   98.0000, NULL, NULL, 100.0000, 198.0000, 8.5000, 1, 'MO-20261110-001 外协回料'),
(1, 1, NULL, 5, 'B-SF-20261108', 'OS_SEND',    2, 'FL202611100002', -100.0000, NULL, NULL, 198.0000,  98.0000, 8.5000, 1, 'MO-20261110-002 外协发料'),
(1, 1, NULL, 5, 'B-SF-20261108', 'OS_RECEIVE', 2, 'HL202611100002',  100.0000, NULL, NULL,  98.0000, 198.0000, 8.5000, 1, 'MO-20261110-002 外协回料');

-- ---------- ★ 余料自动生成记录（Demo） ----------
-- MO-20261110-001 下料 Q235 大板后剩余 200×2440mm 余料
-- 重量 = 2.0×200×2440×7.85÷1e6 = 7.6616 ≈ 7.662 kg
INSERT INTO t_remnant (
    tenant_id, remnant_no, source_order_id, material_id, material_grade, thickness_mm,
    width_mm, length_mm, weight_kg, warehouse_id, status, is_auto_gen, remark
) VALUES (
    1, 'YL202611100001', 1, 1, 'Q235', 2.0,
    200, 2440, 7.662, 3, 1, TRUE, 'MO-20261110-001 激光切割下料自动生成'
);

-- ---------- ★ 外协发料 / 回料（Demo：材料 5 底板半成品） ----------
-- 发料单 2 张（各 100 件，status=2=已发料），回料单 2 张（98 / 100 件）
-- 明细表 t_outsourcing_issue_item / t_outsourcing_return_item 无 tenant_id / is_deleted 列
INSERT INTO t_outsourcing_issue (tenant_id, doc_no, order_id, supplier_id, issue_date, total_qty, remark, status) VALUES
(1, 'FL202611100001', 1, 1, '2026-11-10', 100.0000, 'MO-20261110-001 外协发料', 2),
(1, 'FL202611100002', 2, 1, '2026-11-10', 100.0000, 'MO-20261110-002 外协发料', 2);

INSERT INTO t_outsourcing_issue_item (issue_id, material_id, quantity, unit_cost, amount, remark) VALUES
(1, 5, 100.0000, 8.5000, 850.00, '底板半成品 100 件'),
(2, 5, 100.0000, 8.5000, 850.00, '底板半成品 100 件');

INSERT INTO t_outsourcing_return (tenant_id, doc_no, issue_id, order_id, supplier_id, return_date, total_qty, remark, status) VALUES
(1, 'HL202611100001', 1, 1, 1, '2026-11-10',  98.0000, 'MO-20261110-001 外协回料（损耗 2）', 2),
(1, 'HL202611100002', 2, 2, 1, '2026-11-10', 100.0000, 'MO-20261110-002 外协回料', 2);

INSERT INTO t_outsourcing_return_item (return_id, material_id, quantity, remark) VALUES
(1, 5,  98.0000, '底板半成品回料 98 件'),
(2, 5, 100.0000, '底板半成品回料 100 件');

-- ---------- ★ 外协费用（Demo：单工单全额 + 按回料数量占比跨工单分摊） ----------
INSERT INTO t_outsourcing_fee (tenant_id, fee_no, supplier_id, process_id, fee_date, total_amount, settle_method, is_allocated, remark) VALUES
(1, 'OF202611100001', 2, 5, '2026-11-10',  500.00, 'BY_ORDER',  TRUE, '电镀外协加工费（单工单）'),
(1, 'OF202611100002', 2, 6, '2026-11-11', 1200.00, 'BY_RETURN_QTY', TRUE, '喷塑外协加工费（按回料数量占比分摊到两个工单）');

-- 分摊口径（BY_RETURN_QTY，ratio 6 位/amount 2 位 HALF_UP，最后一个工单吃尾差，保证 Σamount = total_amount）：
--   回料数量 MO-001 = 98，MO-002 = 100，合计 198
--   1200 × 98 / 198  = 593.9388 → 593.94
--   1200 − 593.94               = 606.06
INSERT INTO t_outsourcing_fee_allocation (tenant_id, fee_id, order_id, ratio, amount) VALUES
(1, 1, 1, 1.000000, 500.00),
(1, 2, 1, 0.494949, 593.94),
(1, 2, 2, 0.505051, 606.06);

-- ---------- ★ 工单成本（缓存快照，口径与 OrderCostService.calcAndSave 完全一致；
--            可用 POST /order-cost/recalc-all 重新生成，结果应一致） ----------
-- MO-001：材料 = 3 张 × 271.0688 - 余料回冲(7.662÷1000×5800=44.4396) = 813.2064 - 44.4396 = 768.77
--         外协 = 500.00(BY_ORDER) + 593.94(BY_RETURN_QTY) = 1093.94；人工 = 50×0.80 + 30×1.20 = 76.00
--         收入 = 25000 × LEAST(30,50)/50 = 15000.00 → 总成本 1938.71，毛利 13061.29，毛利率 0.8708
-- MO-002：材料 = 5 张 × 146.0100 = 730.05（无余料回冲）；外协 = 606.06；人工 = 0
--         收入 = 8000 × LEAST(60,100)/100 = 4800.00 → 总成本 1336.11，毛利 3463.89，毛利率 0.7216
INSERT INTO t_order_cost (
    tenant_id, order_id, material_cost, outsource_cost, labor_cost, mfg_overhead,
    total_cost, revenue, gross_profit, gross_profit_rate, calc_time
) VALUES
(1, 1,  768.77, 1093.94, 76.00, 2400.00, 4338.71, 15000.00, 10661.29, 0.7108, NOW()),
(1, 2,  730.05,  606.06,  0.00, 0.00, 1336.11,  4800.00,  3463.89, 0.7216, NOW());

-- ---------- 车间派工 ----------
INSERT INTO t_order_task (tenant_id, order_id, process_id, process_name_snapshot, route_seq_no, assignee_id, team_id, plan_quantity, finished_qty, start_at, end_at, status) VALUES
(1, 1, 1, '激光切割', 1, 4, NULL, 50.0, 50.0, NOW(), NOW(), 4),
(1, 1, 2, '冲压',     2, 4, NULL, 50.0, 30.0, NOW(), NULL,  2);

-- ---------- 报工记录 ----------
INSERT INTO t_order_report (tenant_id, order_id, task_id, reporter_id, finish_qty, defect_qty, report_time) VALUES
(1, 1, 1, 4, 50.0, 0, NOW() - INTERVAL '2 hours'),
(1, 1, 2, 4, 30.0, 1, NOW() - INTERVAL '1 hour');

-- ---------- 模具 Demo ----------
INSERT INTO t_mold (tenant_id, mold_code, mold_name, product_id, warning_stroke, max_stroke, current_stroke, status) VALUES
(1, 'MD-PRD-001-A', '外壳A型冲压模', 1, 8000, 20000, 5620, 1);

-- ---------- 绩效工资 / 报表中心 子菜单（补充） ----------
INSERT INTO t_menu (parent_id, menu_code, menu_name, route_path, component_path, icon, sort_order) VALUES
(10, 'wage-record',      '计件工资', 'record',     'views/wage/WageRecord',            NULL, 1),
(11, 'report-production','生产报表', 'production', 'views/reports/ProductionReport',   NULL, 1),
(11, 'report-stock',     '库存报表', 'stock',      'views/reports/StockReport',        NULL, 2);

-- ============================================================================
-- V1.1 增量演示数据（补齐销售/采购/库存/模具/质量/成本/工资模块的可演示内容）
-- 依赖上方基础数据的主键：仓库 1..3、客户 1..2、供应商 1..2、工序 1..6、
-- 物料 1..5、产品 1..2、用户 1..5、销售订单 1..2、工单 1..2、模具 1
-- ============================================================================

-- ---------- 租户功能开关（全部开放） ----------
INSERT INTO t_tenant_feature (tenant_id, feature_code, enabled) VALUES
(1, 'PLATE_MATERIAL',   TRUE),
(1, 'REMNANT_LEDGER',   TRUE),
(1, 'OUTSOURCING_MGMT', TRUE),
(1, 'OUTSOURCING_FEE',  TRUE),
(1, 'MOLD_MGMT',        TRUE),
(1, 'COST_MANAGEMENT',  TRUE)
ON CONFLICT (tenant_id, feature_code) DO UPDATE SET enabled = TRUE;

-- ---------- 送货单 ----------
INSERT INTO t_delivery_note (tenant_id, note_no, sales_order_id, customer_id, delivery_date, signed_by, signed_at, remark, status, created_by) VALUES
(1, 'DN-20261112-001', 1, 1, '2026-11-12', '李经理', NOW() - INTERVAL '1 day', '首批交付', 2, 1),
(1, 'DN-20261113-001', NULL, 2, '2026-11-13', NULL,     NULL,                  '待签收',   1, 1);

INSERT INTO t_delivery_note_item (note_id, material_id, quantity, remark) VALUES
((SELECT id FROM t_delivery_note WHERE note_no = 'DN-20261112-001'), 1,  30.0000, 'Q235 钢板 30 张'),
((SELECT id FROM t_delivery_note WHERE note_no = 'DN-20261113-001'), 2, 100.0000, 'SPCC 薄板 100 张');

-- ---------- 采购订单 ----------
INSERT INTO t_purchase_order (tenant_id, order_no, supplier_id, order_date, expected_date, total_amount, remark, status, created_by) VALUES
(1, 'PO-20261112-001', 1, '2026-11-12', '2026-11-18', 29000.00, 'Q235 采购 5 吨', 2, 1),
(1, 'PO-20261113-001', 2, '2026-11-13', '2026-11-20',  6000.00, '衬套/螺栓采购',  1, 1);

INSERT INTO t_purchase_order_item (order_id, material_id, quantity, unit_price, amount, quantity_ton, quantity_sheet, remark) VALUES
((SELECT id FROM t_purchase_order WHERE order_no = 'PO-20261112-001'), 1,     5.0000, 5800.0000, 29000.00, 5.0000, 107.0000, '按吨采购'),
((SELECT id FROM t_purchase_order WHERE order_no = 'PO-20261113-001'), 4,  2000.0000,    2.5000,  5000.00, NULL,   NULL,     '橡胶衬套'),
((SELECT id FROM t_purchase_order WHERE order_no = 'PO-20261113-001'), 3, 20000.0000,    0.0500,  1000.00, NULL,   NULL,     'M8 螺栓');

-- ---------- 采购入库 ----------
INSERT INTO t_purchase_receipt (tenant_id, receipt_no, purchase_order_id, supplier_id, receipt_date, warehouse_id, remark, status, created_by) VALUES
(1, 'PR-20261113-001', (SELECT id FROM t_purchase_order WHERE order_no = 'PO-20261112-001'), 1, '2026-11-13', 1, 'Q235 到货入库', 2, 1);

INSERT INTO t_purchase_receipt_item (receipt_id, material_id, quantity, quantity_ton, quantity_sheet, batch_no, remark) VALUES
((SELECT id FROM t_purchase_receipt WHERE receipt_no = 'PR-20261113-001'), 1, 5.0000, 5.0000, 107.0000, 'B20261113-01', '板材按吨入库');

-- ---------- 库存盘点 ----------
INSERT INTO t_stock_check (tenant_id, check_no, warehouse_id, check_date, status) VALUES
(1, 'SC-20261113-001', 1, '2026-11-13', 2);

INSERT INTO t_stock_check_item (check_id, material_id, system_qty, actual_qty, diff_qty) VALUES
((SELECT id FROM t_stock_check WHERE check_no = 'SC-20261113-001'), 1,   20.0000,   19.0000,  -1.0000),
((SELECT id FROM t_stock_check WHERE check_no = 'SC-20261113-001'), 3, 5000.0000, 5000.0000,   0.0000);

-- ---------- 废料登记 ----------
INSERT INTO t_waste (tenant_id, waste_no, order_id, material_id, remnant_id, reason, quantity, weight_kg, remark, created_by) VALUES
(1, 'WS-20261113-001', 1, 1, NULL, '边角料', 3.0000, 140.2080, '激光切割边角料', 4);

-- ---------- 模具领用归还 ----------
INSERT INTO t_mold_usage (tenant_id, mold_id, order_id, user_id, check_out_at, check_in_at, stroke_added, remark) VALUES
(1, 1, 1, 4, NOW() - INTERVAL '3 days', NOW() - INTERVAL '2 days', 1200, '外壳A型首件生产'),
(1, 1, 1, 4, NOW() - INTERVAL '1 day',  NULL,                        0, '二批生产领用，未归还');

-- ---------- 修模记录 ----------
INSERT INTO t_mold_repair (tenant_id, mold_id, repair_date, repair_content, repair_cost, done_at, remark) VALUES
(1, 1, '2026-11-11', '更换导柱并抛光型腔', 800.00, NOW() - INTERVAL '2 days', '例行保养 + 修模');

-- ---------- 质检单 ----------
INSERT INTO t_qc_order (tenant_id, qc_no, order_id, qc_type, sample_qty, pass_qty, defect_qty, inspector_id, qc_time, result, remark) VALUES
(1, 'QC-20261113-001', 1, 'FIRST',  5.0000,  5.0000, 0.0000, 3, NOW() - INTERVAL '2 days', 1, '首件检验合格'),
(1, 'QC-20261113-002', 1, 'FINAL', 30.0000, 29.0000, 1.0000, 3, NOW() - INTERVAL '1 hour', 2, '终检发现 1 件不良');

-- ---------- 不良记录 ----------
INSERT INTO t_defect_record (tenant_id, qc_order_id, order_id, defect_reason_id, defect_desc, defect_qty, image_urls, reporter_id, report_time, batch_no, sn_code) VALUES
(1, (SELECT id FROM t_qc_order WHERE qc_no = 'QC-20261113-002'), 1, NULL, '折弯角度偏差，超差 0.5mm', 1.0000, NULL, 3, NOW() - INTERVAL '1 hour', 'B20261113-01', NULL);

-- ---------- 制造费用 ----------
INSERT INTO t_mfg_overhead (tenant_id, period, category, amount, allocate_rule, remark) VALUES
(1, '2026-11', 'ELECTRICITY', 8600.00, 'HOUR',  '11 月生产电费'),
(1, '2026-11', 'RENT',       15000.00, 'EQUAL', '11 月厂租'),
(1, '2026-11', 'WATER',       1200.00, 'QTY',   '11 月水费');

-- ---------- 计件工资 ----------
INSERT INTO t_wage_record (tenant_id, period, user_id, order_id, process_id, finish_qty, unit_price, amount, remark) VALUES
(1, '2026-11', 4, 1, 1, 50.0000, 0.8000, 40.00, '激光切割计件'),
(1, '2026-11', 4, 1, 2, 30.0000, 1.2000, 36.00, '冲压计件'),
(1, '2026-11', 3, 1, 3, 20.0000, 1.0000, 20.00, '折弯计件');

-- ---------- BOM 档案 ----------
INSERT INTO t_bom (tenant_id, product_id, parent_bom_id, material_id, quantity, scrap_rate, remark) VALUES
(1, (SELECT id FROM t_product WHERE product_code = 'PRD-001'), NULL, (SELECT id FROM t_material WHERE material_code = 'MT-PL-Q235-2.0'), 1.5000, 0.0200, '外壳底板用料'),
(1, (SELECT id FROM t_product WHERE product_code = 'PRD-001'), NULL, (SELECT id FROM t_material WHERE material_code = 'MT-SCREW-8M'),    8.0000, 0.0100, '装配螺栓'),
(1, (SELECT id FROM t_product WHERE product_code = 'PRD-002'), NULL, (SELECT id FROM t_material WHERE material_code = 'MT-PL-SPCC-1.5'), 2.0000, 0.0300, '支架主体用料');

-- ---------- 角色 + 用户角色 ----------
INSERT INTO t_role (tenant_id, role_code, role_name, description) VALUES
(1, 'ADMIN',      '超级管理员', '拥有系统全部菜单与操作权限'),
(1, 'SALES',      '销售跟单员', '销售订单、送货单、客户档案管理'),
(1, 'PURCHASE',   '采购员',     '采购订单、采购入库、供应商档案管理'),
(1, 'PRODUCTION', '生产主管',   '工单、BOM、派工任务、报工记录管理'),
(1, 'WAREHOUSE',  '仓库管理员', '库存、出入库、盘点、废料管理'),
(1, 'QC',         '质检员',     '质检单、不良记录管理'),
(1, 'FINANCE',    '财务会计',   '成本核算、计件工资、报表查看');

INSERT INTO t_user_role (user_id, role_id) VALUES
((SELECT id FROM t_user WHERE username = 'admin'),   (SELECT id FROM t_role WHERE tenant_id = 1 AND role_code = 'ADMIN')),
((SELECT id FROM t_user WHERE username = 'demo'),    (SELECT id FROM t_role WHERE tenant_id = 1 AND role_code = 'SALES')),
((SELECT id FROM t_user WHERE username = 'wareho'),  (SELECT id FROM t_role WHERE tenant_id = 1 AND role_code = 'WAREHOUSE')),
((SELECT id FROM t_user WHERE username = 'worker1'), (SELECT id FROM t_role WHERE tenant_id = 1 AND role_code = 'PRODUCTION')),
((SELECT id FROM t_user WHERE username = 'boss'),    (SELECT id FROM t_role WHERE tenant_id = 1 AND role_code = 'FINANCE'));

-- ---------- 权限点 + 角色-菜单授权 ----------
-- 权限点：菜单即权限（t_permission.id = t_menu.id）
INSERT INTO t_permission (id, perm_code, perm_name, module)
SELECT m.id, 'MENU_' || m.id, m.menu_name, m.menu_code FROM t_menu m
ON CONFLICT (id) DO NOTHING;

-- ADMIN：全部菜单
INSERT INTO t_role_permission (role_id, perm_id)
SELECT r.id, m.id FROM t_role r CROSS JOIN t_menu m
WHERE r.tenant_id = 1 AND r.role_code = 'ADMIN'
ON CONFLICT DO NOTHING;

-- SALES：首页 + 销售管理
INSERT INTO t_role_permission (role_id, perm_id)
SELECT r.id, v.menu_id FROM t_role r JOIN (VALUES (1),(2),(13),(14),(15)) AS v(menu_id) ON TRUE
WHERE r.tenant_id = 1 AND r.role_code = 'SALES' ON CONFLICT DO NOTHING;

-- PURCHASE：首页 + 采购管理
INSERT INTO t_role_permission (role_id, perm_id)
SELECT r.id, v.menu_id FROM t_role r JOIN (VALUES (1),(3),(16),(17),(18)) AS v(menu_id) ON TRUE
WHERE r.tenant_id = 1 AND r.role_code = 'PURCHASE' ON CONFLICT DO NOTHING;

-- PRODUCTION：首页 + 生产管理
INSERT INTO t_role_permission (role_id, perm_id)
SELECT r.id, v.menu_id FROM t_role r JOIN (VALUES (1),(4),(19),(20),(21),(22)) AS v(menu_id) ON TRUE
WHERE r.tenant_id = 1 AND r.role_code = 'PRODUCTION' ON CONFLICT DO NOTHING;

-- WAREHOUSE：首页 + 库存管理
INSERT INTO t_role_permission (role_id, perm_id)
SELECT r.id, v.menu_id FROM t_role r JOIN (VALUES (1),(6),(26),(27),(28),(29),(30),(31),(32)) AS v(menu_id) ON TRUE
WHERE r.tenant_id = 1 AND r.role_code = 'WAREHOUSE' ON CONFLICT DO NOTHING;

-- QC：首页 + 质量管理
INSERT INTO t_role_permission (role_id, perm_id)
SELECT r.id, v.menu_id FROM t_role r JOIN (VALUES (1),(8),(36),(37)) AS v(menu_id) ON TRUE
WHERE r.tenant_id = 1 AND r.role_code = 'QC' ON CONFLICT DO NOTHING;

-- FINANCE：首页 + 成本管理 + 绩效工资 + 报表中心
INSERT INTO t_role_permission (role_id, perm_id)
SELECT r.id, v.menu_id FROM t_role r JOIN (VALUES (1),(9),(38),(39),(10),(43),(11),(44),(45)) AS v(menu_id) ON TRUE
WHERE r.tenant_id = 1 AND r.role_code = 'FINANCE' ON CONFLICT DO NOTHING;
