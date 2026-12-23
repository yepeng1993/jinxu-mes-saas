-- ============================================================================
-- V8__drawing_cost_menu.sql
-- 目的：新增「图纸测算成本」独立菜单入口（前端 views/agent/DrawingCost.vue）。
-- ⚠️ 手工迁移脚本（项目未启用 Flyway 自动迁移），可重复执行。
-- ============================================================================

-- 1. 菜单（与「智能能力」同级，排在基础资料之后）
INSERT INTO t_menu (parent_id, menu_code, menu_name, route_path, component_path, icon, sort_order, visible)
SELECT 0, 'drawing-cost', '图纸测算成本', 'drawing-cost', 'views/agent/DrawingCost', 'Document', 13, TRUE
WHERE NOT EXISTS (SELECT 1 FROM t_menu WHERE menu_code = 'drawing-cost');

-- 2. 菜单权限（沿用 MENU_<id> 编码规则）
INSERT INTO t_permission (id, perm_code, perm_name, module)
SELECT m.id, 'MENU_' || m.id, m.menu_name, m.menu_code
FROM t_menu m
WHERE m.menu_code = 'drawing-cost'
  AND NOT EXISTS (SELECT 1 FROM t_permission p WHERE p.id = m.id);

-- 3. 与「智能能力」保持同一可见范围：已拥有该菜单权限的角色自动获得新菜单
INSERT INTO t_role_permission (role_id, perm_id)
SELECT DISTINCT rp.role_id, m2.id
FROM t_role_permission rp
JOIN t_menu m1 ON m1.id = rp.perm_id AND m1.menu_code = 'agent'
JOIN t_menu m2 ON m2.menu_code = 'drawing-cost'
WHERE NOT EXISTS (
    SELECT 1 FROM t_role_permission x WHERE x.role_id = rp.role_id AND x.perm_id = m2.id
);
