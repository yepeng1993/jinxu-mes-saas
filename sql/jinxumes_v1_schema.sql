-- ============================================================================
-- 金序 MES V1.0 数据库 Schema（五金钣金加工行业版）
-- 数据库：PostgreSQL 16+（OceanBase / 达梦仅需微调字段类型）
-- 编码：UTF-8
-- 注意：所有业务表均带 tenant_id，支持 SaaS 多租户；私有化部署单租户置 1 即可
-- ============================================================================

-- ---------- 基础扩展 ----------
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";
CREATE EXTENSION IF NOT EXISTS "pgcrypto";

-- ============================================================================
-- 第一部分：平台底座（多租户 + 行业包 + 权限）
-- ============================================================================

-- 1.1 租户表
CREATE TABLE t_tenant (
    id                  BIGSERIAL PRIMARY KEY,
    tenant_code         VARCHAR(32)  NOT NULL UNIQUE,
    tenant_name         VARCHAR(128) NOT NULL,
    saas_mode           BOOLEAN      NOT NULL DEFAULT FALSE,  -- true=SaaS 多租户；false=私有化单租户
    industry_package    VARCHAR(32)  NOT NULL DEFAULT 'METAL_SHEET',  -- METAL_SHEET/MOTOR_PARTS
    contact_name        VARCHAR(64),
    contact_phone       VARCHAR(32),
    expire_at           TIMESTAMP,                              -- SaaS 到期时间
    status              SMALLINT     NOT NULL DEFAULT 1,        -- 1=正常 2=冻结
    created_at          TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted          BOOLEAN      NOT NULL DEFAULT FALSE
);

-- 1.2 行业包定义表
CREATE TABLE t_industry_package (
    id              BIGSERIAL PRIMARY KEY,
    package_code    VARCHAR(32)  NOT NULL UNIQUE,   -- METAL_SHEET / MOTOR_PARTS
    package_name    VARCHAR(64)  NOT NULL,
    description     VARCHAR(256),
    version         VARCHAR(16),
    enabled         BOOLEAN      NOT NULL DEFAULT TRUE
);

-- 1.3 行业包功能开关（一个行业包下的可开关功能点）
CREATE TABLE t_package_feature (
    id              BIGSERIAL PRIMARY KEY,
    package_code    VARCHAR(32)  NOT NULL REFERENCES t_industry_package(package_code),
    feature_code    VARCHAR(64)  NOT NULL,           -- PLATE_MATERIAL / REMNANT_LEDGER / MOLD_MGMT / OUTSOURCING ...
    feature_name    VARCHAR(64)  NOT NULL,
    default_on      BOOLEAN      NOT NULL DEFAULT TRUE,
    description     VARCHAR(256),
    menu_route      VARCHAR(128)                     -- 对应前端路由，动态菜单用
);

-- 1.4 租户已开通/关闭的功能开关
CREATE TABLE t_tenant_feature (
    id              BIGSERIAL PRIMARY KEY,
    tenant_id       BIGINT       NOT NULL REFERENCES t_tenant(id),
    feature_code    VARCHAR(64)  NOT NULL,
    enabled         BOOLEAN      NOT NULL DEFAULT TRUE,
    UNIQUE (tenant_id, feature_code)
);

-- 1.5 用户
CREATE TABLE t_user (
    id              BIGSERIAL PRIMARY KEY,
    tenant_id       BIGINT       NOT NULL REFERENCES t_tenant(id),
    username        VARCHAR(64)  NOT NULL,
    password_hash   VARCHAR(256) NOT NULL,
    real_name       VARCHAR(64),
    phone           VARCHAR(32),
    email           VARCHAR(128),
    role_type       VARCHAR(32),    -- ADMIN / INTERNAL / WAREHOUSE / ENGINEER / WORKER / BOSS
    avatar_url      VARCHAR(256),
    last_login_at   TIMESTAMP,
    status          SMALLINT     NOT NULL DEFAULT 1,  -- 1=正常 0=禁用
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted      BOOLEAN      NOT NULL DEFAULT FALSE
);
CREATE INDEX idx_user_tenant ON t_user(tenant_id);
CREATE UNIQUE INDEX idx_user_tenant_username ON t_user(tenant_id, username, is_deleted);

-- 1.6 角色与权限（RBAC 简化版）
CREATE TABLE t_role (
    id          BIGSERIAL PRIMARY KEY,
    tenant_id   BIGINT       NOT NULL REFERENCES t_tenant(id),
    role_code   VARCHAR(32)  NOT NULL,
    role_name   VARCHAR(64)  NOT NULL,
    description VARCHAR(256),
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE t_user_role (
    user_id   BIGINT NOT NULL REFERENCES t_user(id),
    role_id   BIGINT NOT NULL REFERENCES t_role(id),
    PRIMARY KEY (user_id, role_id)
);

CREATE TABLE t_permission (
    id          BIGSERIAL PRIMARY KEY,
    perm_code   VARCHAR(64)  NOT NULL UNIQUE,
    perm_name   VARCHAR(64)  NOT NULL,
    module      VARCHAR(32)           -- 对应哪个模块菜单
);

CREATE TABLE t_role_permission (
    role_id     BIGINT NOT NULL REFERENCES t_role(id),
    perm_id     BIGINT NOT NULL REFERENCES t_permission(id),
    PRIMARY KEY (role_id, perm_id)
);

-- 1.7 菜单（后端返回给前端做动态菜单渲染）
CREATE TABLE t_menu (
    id              BIGSERIAL PRIMARY KEY,
    parent_id       BIGINT       DEFAULT 0,
    menu_code       VARCHAR(64)  NOT NULL,
    menu_name       VARCHAR(64)  NOT NULL,
    route_path      VARCHAR(128),          -- 前端路由
    component_path  VARCHAR(128),          -- 前端组件路径
    icon            VARCHAR(64),
    sort_order      INT          DEFAULT 0,
    feature_code    VARCHAR(64),           -- 关联 t_package_feature，开关关闭则菜单隐藏
    visible         BOOLEAN      DEFAULT TRUE
);

-- 1.8 单据编号规则
CREATE TABLE t_doc_no_rule (
    id          BIGSERIAL PRIMARY KEY,
    tenant_id   BIGINT       NOT NULL REFERENCES t_tenant(id),
    doc_type    VARCHAR(32)  NOT NULL,   -- SO/PO/MO/DO/IO/OO/RO/QC...
    prefix      VARCHAR(16),
    date_pattern VARCHAR(16),             -- yyyyMMdd
    seq_length  INT          DEFAULT 4,
    current_seq BIGINT       DEFAULT 0,
    UNIQUE (tenant_id, doc_type)
);


-- ============================================================================
-- 第二部分：基础资料
-- ============================================================================

-- 2.1 客户档案
CREATE TABLE t_customer (
    id              BIGSERIAL PRIMARY KEY,
    tenant_id       BIGINT       NOT NULL REFERENCES t_tenant(id),
    customer_code   VARCHAR(32)  NOT NULL,
    customer_name   VARCHAR(128) NOT NULL,
    contact_name    VARCHAR(64),
    contact_phone   VARCHAR(32),
    contact_email   VARCHAR(128),
    address         VARCHAR(256),
    settle_method   VARCHAR(32),    -- CASH/DA30/DA60/PREPAY
    tax_no          VARCHAR(64),
    remark          VARCHAR(512),
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted      BOOLEAN      NOT NULL DEFAULT FALSE
);
CREATE UNIQUE INDEX idx_customer_tenant_code ON t_customer(tenant_id, customer_code, is_deleted);

-- 2.2 供应商档案
CREATE TABLE t_supplier (
    id              BIGSERIAL PRIMARY KEY,
    tenant_id       BIGINT       NOT NULL REFERENCES t_tenant(id),
    supplier_code   VARCHAR(32)  NOT NULL,
    supplier_name   VARCHAR(128) NOT NULL,
    contact_name    VARCHAR(64),
    contact_phone   VARCHAR(32),
    contact_email   VARCHAR(128),
    address         VARCHAR(256),
    supply_type     VARCHAR(32),    -- RAW_MATERIAL / OUTSOURCING / MOLD
    remark          VARCHAR(512),
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted      BOOLEAN      NOT NULL DEFAULT FALSE
);

-- 2.3 物料分类
CREATE TABLE t_material_category (
    id          BIGSERIAL PRIMARY KEY,
    tenant_id   BIGINT      NOT NULL REFERENCES t_tenant(id),
    parent_id   BIGINT      DEFAULT 0,
    code        VARCHAR(32) NOT NULL,
    name        VARCHAR(64) NOT NULL
);

-- 2.4 物料档案（含板材扩展字段）
CREATE TABLE t_material (
    id              BIGSERIAL PRIMARY KEY,
    tenant_id       BIGINT       NOT NULL REFERENCES t_tenant(id),
    material_code   VARCHAR(32)  NOT NULL,
    material_name   VARCHAR(128) NOT NULL,
    category_id     BIGINT       REFERENCES t_material_category(id),
    spec            VARCHAR(256),
    unit            VARCHAR(16)  NOT NULL DEFAULT 'PCS',    -- 领用/库存单位
    purchase_unit   VARCHAR(16),                           -- 采购单位（板材用 吨）
    safety_stock    DECIMAL(16,4) DEFAULT 0,
    is_plate        BOOLEAN      NOT NULL DEFAULT FALSE,   -- ★ 核心：是否板材
    -- --- 板材专属字段 ---
    material_grade  VARCHAR(32),                           -- Q235 / SPCC / 304 ...
    thickness_mm    DECIMAL(8,3),                          -- 厚度 mm
    width_mm        DECIMAL(8,2),                          -- 幅宽 mm
    length_mm       DECIMAL(8,2),                          -- 长度 mm
    density         DECIMAL(10,4) DEFAULT 7.85,            -- g/cm³ 钢默认 7.85
    sheet_weight    DECIMAL(12,4),                          -- 单张重量 kg = 厚*宽*长*密度/1e6 (自动算)
    ton_to_sheet    DECIMAL(16,4),                         -- 1吨 = ?张 = 1000 / sheet_weight (自动算)
    -- --- 通用 ---
    unit_price      DECIMAL(12,4),                          -- 参考单价
    image_url       VARCHAR(256),
    remark          VARCHAR(512),
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted      BOOLEAN      NOT NULL DEFAULT FALSE
);
CREATE UNIQUE INDEX idx_material_tenant_code ON t_material(tenant_id, material_code, is_deleted);

-- 2.5 仓库 & 库位
CREATE TABLE t_warehouse (
    id              BIGSERIAL PRIMARY KEY,
    tenant_id       BIGINT       NOT NULL REFERENCES t_tenant(id),
    warehouse_code  VARCHAR(32)  NOT NULL,
    warehouse_name  VARCHAR(64)  NOT NULL,
    warehouse_type  VARCHAR(32)  DEFAULT 'RAW',    -- RAW/FG/WASTE/OUTSOURCE
    address         VARCHAR(256),
    manager_id      BIGINT       REFERENCES t_user(id),
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted  BOOLEAN      NOT NULL DEFAULT FALSE
);

CREATE TABLE t_location (
    id          BIGSERIAL PRIMARY KEY,
    tenant_id   BIGINT       NOT NULL REFERENCES t_tenant(id),
    warehouse_id BIGINT      NOT NULL REFERENCES t_warehouse(id),
    loc_code    VARCHAR(32)  NOT NULL,
    loc_name    VARCHAR(64)
);

-- 2.6 工序字典
CREATE TABLE t_process (
    id          BIGSERIAL PRIMARY KEY,
    tenant_id   BIGINT       NOT NULL REFERENCES t_tenant(id),
    process_code VARCHAR(32)  NOT NULL,
    process_name VARCHAR(64)  NOT NULL,
    unit_price  DECIMAL(10,4),                       -- 工序单价（计件工资）
    standard_time DECIMAL(10,2),                     -- 标准工时（分钟/件）
    is_outsource BOOLEAN      DEFAULT FALSE,         -- 是否外协工序
    remark      VARCHAR(256),
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted  BOOLEAN      NOT NULL DEFAULT FALSE
);

-- 2.7 班组
CREATE TABLE t_team (
    id          BIGSERIAL PRIMARY KEY,
    tenant_id   BIGINT       NOT NULL REFERENCES t_tenant(id),
    team_code   VARCHAR(32)  NOT NULL,
    team_name   VARCHAR(64)  NOT NULL,
    leader_id   BIGINT       REFERENCES t_user(id),
    remark      VARCHAR(256)
);

-- 2.8 不良原因字典
CREATE TABLE t_defect_reason (
    id          BIGSERIAL PRIMARY KEY,
    tenant_id   BIGINT       NOT NULL REFERENCES t_tenant(id),
    code        VARCHAR(32)  NOT NULL,
    name        VARCHAR(64)  NOT NULL,
    category    VARCHAR(32)                          -- 划伤/变形/尺寸超差...
);


-- ============================================================================
-- 第三部分：销售
-- ============================================================================

-- 3.1 销售订单
CREATE TABLE t_sales_order (
    id              BIGSERIAL PRIMARY KEY,
    tenant_id       BIGINT       NOT NULL REFERENCES t_tenant(id),
    order_no        VARCHAR(32)  NOT NULL,
    customer_id     BIGINT       NOT NULL REFERENCES t_customer(id),
    order_date      DATE         NOT NULL,
    delivery_date   DATE,
    total_amount    DECIMAL(16,2) DEFAULT 0,
    deposit_amount  DECIMAL(16,2) DEFAULT 0,
    remark          VARCHAR(512),
    status          SMALLINT     NOT NULL DEFAULT 1,   -- 1=草稿 2=已确认 3=生产中 4=交付中 5=已完成 6=已作废
    created_by      BIGINT       REFERENCES t_user(id),
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted      BOOLEAN      NOT NULL DEFAULT FALSE
);
CREATE UNIQUE INDEX idx_sales_order_no ON t_sales_order(tenant_id, order_no, is_deleted);

-- 销售订单明细
CREATE TABLE t_sales_order_item (
    id              BIGSERIAL PRIMARY KEY,
    order_id        BIGINT       NOT NULL REFERENCES t_sales_order(id),
    material_id     BIGINT       NOT NULL REFERENCES t_material(id),
    material_spec   VARCHAR(256),
    quantity        DECIMAL(16,4) NOT NULL,
    unit_price      DECIMAL(12,4) NOT NULL,
    amount          DECIMAL(16,2) NOT NULL,
    remark          VARCHAR(256)
);

-- 3.2 送货单
CREATE TABLE t_delivery_note (
    id              BIGSERIAL PRIMARY KEY,
    tenant_id       BIGINT       NOT NULL REFERENCES t_tenant(id),
    note_no         VARCHAR(32)  NOT NULL,
    sales_order_id  BIGINT       REFERENCES t_sales_order(id),
    customer_id     BIGINT       NOT NULL REFERENCES t_customer(id),
    delivery_date   DATE         NOT NULL,
    signed_by       VARCHAR(64),
    signed_at       TIMESTAMP,
    remark          VARCHAR(512),
    status          SMALLINT     NOT NULL DEFAULT 1,
    created_by      BIGINT       REFERENCES t_user(id),
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE t_delivery_note_item (
    id              BIGSERIAL PRIMARY KEY,
    note_id         BIGINT       NOT NULL REFERENCES t_delivery_note(id),
    material_id     BIGINT       NOT NULL REFERENCES t_material(id),
    quantity        DECIMAL(16,4) NOT NULL,
    remark          VARCHAR(256)
);

-- 3.3 收款记录
CREATE TABLE t_payment_receipt (
    id              BIGSERIAL PRIMARY KEY,
    tenant_id       BIGINT       NOT NULL REFERENCES t_tenant(id),
    receipt_no      VARCHAR(32)  NOT NULL,
    customer_id     BIGINT       NOT NULL REFERENCES t_customer(id),
    amount          DECIMAL(16,2) NOT NULL,
    payment_date    DATE         NOT NULL,
    payment_method  VARCHAR(32),    -- CASH/BANK/WECHAT/ALIPAY
    remark          VARCHAR(512),
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);


-- ============================================================================
-- 第四部分：采购
-- ============================================================================

CREATE TABLE t_purchase_order (
    id              BIGSERIAL PRIMARY KEY,
    tenant_id       BIGINT       NOT NULL REFERENCES t_tenant(id),
    order_no        VARCHAR(32)  NOT NULL,
    supplier_id     BIGINT       NOT NULL REFERENCES t_supplier(id),
    order_date      DATE         NOT NULL,
    expected_date   DATE,
    total_amount    DECIMAL(16,2) DEFAULT 0,
    remark          VARCHAR(512),
    status          SMALLINT     NOT NULL DEFAULT 1,
    created_by      BIGINT       REFERENCES t_user(id),
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted  BOOLEAN      NOT NULL DEFAULT FALSE
);

CREATE TABLE t_purchase_order_item (
    id              BIGSERIAL PRIMARY KEY,
    order_id        BIGINT       NOT NULL REFERENCES t_purchase_order(id),
    material_id     BIGINT       NOT NULL REFERENCES t_material(id),
    quantity        DECIMAL(16,4) NOT NULL,
    unit_price      DECIMAL(12,4) NOT NULL,
    amount          DECIMAL(16,2) NOT NULL,
    -- 板材：录入吨，系统自动换算张
    quantity_ton    DECIMAL(16,4),
    quantity_sheet  DECIMAL(16,4),
    remark          VARCHAR(256)
);

CREATE TABLE t_purchase_receipt (
    id              BIGSERIAL PRIMARY KEY,
    tenant_id       BIGINT       NOT NULL REFERENCES t_tenant(id),
    receipt_no      VARCHAR(32)  NOT NULL,
    purchase_order_id BIGINT     REFERENCES t_purchase_order(id),
    supplier_id     BIGINT       NOT NULL REFERENCES t_supplier(id),
    receipt_date    DATE         NOT NULL,
    warehouse_id    BIGINT       NOT NULL REFERENCES t_warehouse(id),
    remark          VARCHAR(512),
    status          SMALLINT     NOT NULL DEFAULT 1,
    created_by      BIGINT       REFERENCES t_user(id),
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted  BOOLEAN      NOT NULL DEFAULT FALSE
);

CREATE TABLE t_purchase_receipt_item (
    id              BIGSERIAL PRIMARY KEY,
    receipt_id      BIGINT       NOT NULL REFERENCES t_purchase_receipt(id),
    material_id     BIGINT       NOT NULL REFERENCES t_material(id),
    quantity        DECIMAL(16,4) NOT NULL,
    quantity_ton    DECIMAL(16,4),        -- 板材
    quantity_sheet  DECIMAL(16,4),        -- 板材
    batch_no        VARCHAR(64),
    remark          VARCHAR(256)
);


-- ============================================================================
-- 第五部分：生产（核心）
-- ============================================================================

-- 5.1 BOM / 产品档案
CREATE TABLE t_product (
    id              BIGSERIAL PRIMARY KEY,
    tenant_id       BIGINT       NOT NULL REFERENCES t_tenant(id),
    product_code    VARCHAR(32)  NOT NULL,
    product_name    VARCHAR(128) NOT NULL,
    spec            VARCHAR(256),
    category        VARCHAR(64),
    unit            VARCHAR(16)  DEFAULT 'PCS',
    image_url       VARCHAR(256),
    remark          VARCHAR(512),
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted  BOOLEAN      NOT NULL DEFAULT FALSE
);

-- BOM：支持无限层级（parent_id 预埋摩配总成；本期多用单层）
CREATE TABLE t_bom (
    id              BIGSERIAL PRIMARY KEY,
    tenant_id       BIGINT       NOT NULL REFERENCES t_tenant(id),
    product_id      BIGINT       NOT NULL REFERENCES t_product(id),
    parent_bom_id   BIGINT,                        -- 父 BOM，NULL=顶层
    material_id     BIGINT       NOT NULL REFERENCES t_material(id),
    quantity        DECIMAL(16,4) NOT NULL,
    scrap_rate      DECIMAL(5,4)  DEFAULT 0,       -- 损耗率
    remark          VARCHAR(256)
);

-- 5.2 工艺路线
CREATE TABLE t_process_route (
    id              BIGSERIAL PRIMARY KEY,
    tenant_id       BIGINT       NOT NULL REFERENCES t_tenant(id),
    product_id      BIGINT       NOT NULL REFERENCES t_product(id),
    route_name      VARCHAR(64)  NOT NULL,
    is_default      BOOLEAN      DEFAULT TRUE,
    remark          VARCHAR(256),
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE t_process_route_item (
    id              BIGSERIAL PRIMARY KEY,
    route_id        BIGINT       NOT NULL REFERENCES t_process_route(id),
    seq_no          INT          NOT NULL,
    process_id      BIGINT       NOT NULL REFERENCES t_process(id),
    process_name_snapshot VARCHAR(64),           -- 工序名称快照
    unit_price      DECIMAL(10,4),                        -- 工序单价快照
    standard_time   DECIMAL(10,2),                        -- 标准工时快照
    is_outsource    BOOLEAN      DEFAULT FALSE,
    remark          VARCHAR(256)
);

-- 5.3 工单
CREATE TABLE t_production_order (
    id              BIGSERIAL PRIMARY KEY,
    tenant_id       BIGINT       NOT NULL REFERENCES t_tenant(id),
    order_no        VARCHAR(32)  NOT NULL,
    product_id      BIGINT       NOT NULL REFERENCES t_product(id),
    product_name_snapshot VARCHAR(128),
    plan_quantity   DECIMAL(16,4) NOT NULL,
    finished_qty    DECIMAL(16,4) DEFAULT 0,
    defect_qty      DECIMAL(16,4) DEFAULT 0,
    rework_qty      DECIMAL(16,4) DEFAULT 0,
    plan_start_date DATE,
    plan_end_date   DATE,
    actual_start_at TIMESTAMP,
    actual_end_at   TIMESTAMP,
    sales_order_id  BIGINT       REFERENCES t_sales_order(id),
    priority        SMALLINT     DEFAULT 3,   -- 1最高 5最低
    status          SMALLINT     NOT NULL DEFAULT 1,
    -- 1=待开工 2=生产中 3=暂停 4=待质检 5=完工 6=已入库 7=作废
    remark          VARCHAR(512),
    created_by      BIGINT       REFERENCES t_user(id),
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted      BOOLEAN      NOT NULL DEFAULT FALSE
);
CREATE UNIQUE INDEX idx_po_no ON t_production_order(tenant_id, order_no, is_deleted);
CREATE INDEX idx_po_product ON t_production_order(tenant_id, product_id);
CREATE INDEX idx_po_status ON t_production_order(tenant_id, status);

-- 5.4 派工任务
CREATE TABLE t_order_task (
    id              BIGSERIAL PRIMARY KEY,
    tenant_id       BIGINT       NOT NULL REFERENCES t_tenant(id),
    order_id        BIGINT       NOT NULL REFERENCES t_production_order(id),
    process_id      BIGINT       NOT NULL REFERENCES t_process(id),
    process_name_snapshot VARCHAR(64),
    route_seq_no    INT          NOT NULL,
    assignee_id     BIGINT       REFERENCES t_user(id),
    team_id         BIGINT       REFERENCES t_team(id),
    plan_quantity   DECIMAL(16,4) NOT NULL,
    finished_qty    DECIMAL(16,4) DEFAULT 0,
    defect_qty      DECIMAL(16,4) DEFAULT 0,
    start_at        TIMESTAMP,
    end_at          TIMESTAMP,
    status          SMALLINT     NOT NULL DEFAULT 1,   -- 1=待接收 2=进行中 3=暂停 4=完成
    remark          VARCHAR(256),
    force_start_reason VARCHAR(200),   -- 强制开工原因（越过前道工序联锁时填写，正常开工为空）
    force_start_by  BIGINT,            -- 强制开工操作人ID
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted  BOOLEAN      NOT NULL DEFAULT FALSE
);

-- 5.5 报工记录（工人 H5 扫码报工）
CREATE TABLE t_order_report (
    id              BIGSERIAL PRIMARY KEY,
    tenant_id       BIGINT       NOT NULL REFERENCES t_tenant(id),
    order_id        BIGINT       NOT NULL REFERENCES t_production_order(id),
    task_id         BIGINT       REFERENCES t_order_task(id),
    reporter_id     BIGINT       NOT NULL REFERENCES t_user(id),
    team_id         BIGINT       REFERENCES t_team(id),
    finish_qty      DECIMAL(16,4) NOT NULL,
    defect_qty      DECIMAL(16,4) DEFAULT 0,
    rework_qty      DECIMAL(16,4) DEFAULT 0,
    report_time     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    duration_min    DECIMAL(10,2),          -- 实际耗时
    remark          VARCHAR(512),
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted  BOOLEAN      NOT NULL DEFAULT FALSE
);
CREATE INDEX idx_order_report ON t_order_report(tenant_id, order_id);


-- ============================================================================
-- 第六部分：库存
-- ============================================================================

-- 6.1 实时库存汇总
CREATE TABLE t_stock (
    id              BIGSERIAL PRIMARY KEY,
    tenant_id       BIGINT       NOT NULL REFERENCES t_tenant(id),
    warehouse_id    BIGINT       NOT NULL REFERENCES t_warehouse(id),
    location_id     BIGINT       REFERENCES t_location(id),
    material_id     BIGINT       NOT NULL REFERENCES t_material(id),
    batch_no        VARCHAR(64),
    quantity        DECIMAL(16,4) NOT NULL DEFAULT 0,
    quantity_ton    DECIMAL(16,4),          -- 板材
    quantity_sheet  DECIMAL(16,4),          -- 板材
    avg_unit_cost   DECIMAL(12,4),          -- 移动平均成本
    last_update_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (tenant_id, warehouse_id, location_id, material_id, batch_no)
);

-- 6.2 入库单（含采购入库、成品入库）
CREATE TABLE t_stock_in (
    id              BIGSERIAL PRIMARY KEY,
    tenant_id       BIGINT       NOT NULL REFERENCES t_tenant(id),
    doc_no          VARCHAR(32)  NOT NULL,
    doc_type        VARCHAR(32)  NOT NULL,   -- PURCHASE / FINISHED / RETURN / OUTSOURCE / REMNANT
    ref_order_no    VARCHAR(32),             -- 关联采购单/工单/外协单 等
    warehouse_id    BIGINT       NOT NULL REFERENCES t_warehouse(id),
    in_date         DATE         NOT NULL,
    remark          VARCHAR(512),
    status          SMALLINT     NOT NULL DEFAULT 2,   -- 1=草稿 2=已入库
    created_by      BIGINT       REFERENCES t_user(id),
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted  BOOLEAN      NOT NULL DEFAULT FALSE
);

CREATE TABLE t_stock_in_item (
    id              BIGSERIAL PRIMARY KEY,
    stock_in_id     BIGINT       NOT NULL REFERENCES t_stock_in(id),
    material_id     BIGINT       NOT NULL REFERENCES t_material(id),
    quantity        DECIMAL(16,4) NOT NULL,
    quantity_ton    DECIMAL(16,4),
    quantity_sheet  DECIMAL(16,4),
    batch_no        VARCHAR(64),
    unit_cost       DECIMAL(12,4),
    location_id     BIGINT       REFERENCES t_location(id),
    remark          VARCHAR(256),
    tenant_id   BIGINT       NOT NULL REFERENCES t_tenant(id),
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted  BOOLEAN      NOT NULL DEFAULT FALSE
);

-- 6.3 领料单 / 出库单
CREATE TABLE t_stock_out (
    id              BIGSERIAL PRIMARY KEY,
    tenant_id       BIGINT       NOT NULL REFERENCES t_tenant(id),
    doc_no          VARCHAR(32)  NOT NULL,
    doc_type        VARCHAR(32)  NOT NULL,   -- ISSUE / SALES / OUTSOURCE / SCRAP
    ref_order_no    VARCHAR(32),
    warehouse_id    BIGINT       NOT NULL REFERENCES t_warehouse(id),
    out_date        DATE         NOT NULL,
    remark          VARCHAR(512),
    status          SMALLINT     NOT NULL DEFAULT 2,
    created_by      BIGINT       REFERENCES t_user(id),
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted  BOOLEAN      NOT NULL DEFAULT FALSE
);

CREATE TABLE t_stock_out_item (
    id              BIGSERIAL PRIMARY KEY,
    stock_out_id    BIGINT       NOT NULL REFERENCES t_stock_out(id),
    material_id     BIGINT       NOT NULL REFERENCES t_material(id),
    remnant_id      BIGINT,                   -- ★ 领料可直接选余料！关联 t_remnant
    quantity        DECIMAL(16,4) NOT NULL,
    batch_no        VARCHAR(64),
    location_id     BIGINT       REFERENCES t_location(id),
    unit_cost       DECIMAL(12,4),
    remark          VARCHAR(256),
    tenant_id   BIGINT       NOT NULL REFERENCES t_tenant(id),
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted  BOOLEAN      NOT NULL DEFAULT FALSE
);

-- ---------- ★ 库存流水（R4 红线：任一 stock 变动必有流水；对平口径见注释） ----------
CREATE TABLE t_stock_flow (
    id              BIGSERIAL PRIMARY KEY,
    tenant_id       BIGINT       NOT NULL REFERENCES t_tenant(id),
    warehouse_id    BIGINT       NOT NULL REFERENCES t_warehouse(id),
    location_id     BIGINT       REFERENCES t_location(id),
    material_id     BIGINT       NOT NULL REFERENCES t_material(id),
    batch_no        VARCHAR(64),
    biz_type        VARCHAR(32)  NOT NULL,   -- STOCK_IN / ISSUE / CANCEL_IN / CANCEL_OUT / RETURN
    biz_id          BIGINT,                  -- 来源单据头 id
    biz_no          VARCHAR(32),             -- 来源单据号
    quantity        DECIMAL(16,4) NOT NULL,  -- 带符号：+入 −出
    quantity_ton    DECIMAL(16,4),
    quantity_sheet  DECIMAL(16,4),
    before_qty      DECIMAL(16,4),
    after_qty       DECIMAL(16,4),
    unit_cost       DECIMAL(12,4),
    operator_id     BIGINT       REFERENCES t_user(id),
    remark          VARCHAR(256),
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted      BOOLEAN      NOT NULL DEFAULT FALSE
);
-- 对平口径：按 (tenant_id, warehouse_id, location_id, material_id, batch_no) 分组的 SUM(quantity) 必须 = t_stock.quantity
CREATE INDEX idx_stock_flow ON t_stock_flow(tenant_id, material_id, warehouse_id);

-- 6.4 ★ 余料台账（核心差异化）
CREATE TABLE t_remnant (
    id              BIGSERIAL PRIMARY KEY,
    tenant_id       BIGINT       NOT NULL REFERENCES t_tenant(id),
    remnant_no      VARCHAR(32)  NOT NULL,
    source_order_id BIGINT       REFERENCES t_production_order(id),  -- 来源工单
    material_id     BIGINT       NOT NULL REFERENCES t_material(id), -- 原板材物料
    material_grade  VARCHAR(32),                                      -- 材质快照
    thickness_mm    DECIMAL(8,3),                                     -- 厚度快照
    width_mm        DECIMAL(8,2) NOT NULL,                             -- 剩余幅宽
    length_mm       DECIMAL(8,2) NOT NULL,                            -- 剩余长度
    weight_kg       DECIMAL(12,4),                                    -- 估算重量
    warehouse_id    BIGINT       NOT NULL REFERENCES t_warehouse(id),
    location_id     BIGINT       REFERENCES t_location(id),
    status          SMALLINT     NOT NULL DEFAULT 1,   -- 1=可用 2=已领用 3=已报废
    is_auto_gen     BOOLEAN      NOT NULL DEFAULT TRUE,  -- true=下料自动生成 false=手动登记
    used_by_out_id  BIGINT,                              -- 被哪个出库单领用
    remark          VARCHAR(512),
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted  BOOLEAN      NOT NULL DEFAULT FALSE
);
CREATE UNIQUE INDEX idx_remnant_no ON t_remnant(tenant_id, remnant_no);
CREATE INDEX idx_remnant_source ON t_remnant(tenant_id, source_order_id);
CREATE INDEX idx_remnant_status ON t_remnant(tenant_id, status);

-- 6.5 废料登记
CREATE TABLE t_waste (
    id              BIGSERIAL PRIMARY KEY,
    tenant_id       BIGINT       NOT NULL REFERENCES t_tenant(id),
    waste_no        VARCHAR(32)  NOT NULL,
    order_id        BIGINT       REFERENCES t_production_order(id),
    material_id     BIGINT       REFERENCES t_material(id),
    remnant_id      BIGINT       REFERENCES t_remnant(id),
    reason          VARCHAR(64),
    quantity        DECIMAL(16,4) NOT NULL,
    weight_kg       DECIMAL(12,4),
    remark          VARCHAR(512),
    created_by      BIGINT       REFERENCES t_user(id),
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted  BOOLEAN      NOT NULL DEFAULT FALSE
);

-- 6.6 库存盘点
CREATE TABLE t_stock_check (
    id              BIGSERIAL PRIMARY KEY,
    tenant_id       BIGINT       NOT NULL REFERENCES t_tenant(id),
    check_no        VARCHAR(32)  NOT NULL,
    warehouse_id    BIGINT       NOT NULL REFERENCES t_warehouse(id),
    check_date      DATE         NOT NULL,
    status          SMALLINT     NOT NULL DEFAULT 1,   -- 1=草稿 2=已盘
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE t_stock_check_item (
    id              BIGSERIAL PRIMARY KEY,
    check_id        BIGINT       NOT NULL REFERENCES t_stock_check(id),
    material_id     BIGINT       NOT NULL REFERENCES t_material(id),
    system_qty      DECIMAL(16,4),
    actual_qty      DECIMAL(16,4),
    diff_qty        DECIMAL(16,4)
);


-- ============================================================================
-- 第七部分：外协管理（独立模块）
-- ============================================================================

-- 7.1 外协发料单
CREATE TABLE t_outsourcing_issue (
    id              BIGSERIAL PRIMARY KEY,
    tenant_id       BIGINT       NOT NULL REFERENCES t_tenant(id),
    doc_no          VARCHAR(32)  NOT NULL,
    order_id        BIGINT       NOT NULL REFERENCES t_production_order(id),   -- 绑定工单
    supplier_id     BIGINT       NOT NULL REFERENCES t_supplier(id),
    issue_date      DATE         NOT NULL,
    total_qty       DECIMAL(16,4),
    remark          VARCHAR(512),
    status          SMALLINT     NOT NULL DEFAULT 2,   -- 1=草稿 2=已发料
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted  BOOLEAN      NOT NULL DEFAULT FALSE
);

CREATE TABLE t_outsourcing_issue_item (
    id              BIGSERIAL PRIMARY KEY,
    issue_id        BIGINT       NOT NULL REFERENCES t_outsourcing_issue(id),
    material_id     BIGINT       NOT NULL REFERENCES t_material(id),
    quantity        DECIMAL(16,4) NOT NULL,
    unit_cost       DECIMAL(12,4),
    amount          DECIMAL(16,2),
    remark          VARCHAR(256)
);

-- 7.2 外协回料单
CREATE TABLE t_outsourcing_return (
    id              BIGSERIAL PRIMARY KEY,
    tenant_id       BIGINT       NOT NULL REFERENCES t_tenant(id),
    doc_no          VARCHAR(32)  NOT NULL,
    issue_id        BIGINT       REFERENCES t_outsourcing_issue(id),
    order_id        BIGINT       NOT NULL REFERENCES t_production_order(id),
    supplier_id     BIGINT       NOT NULL REFERENCES t_supplier(id),
    return_date     DATE         NOT NULL,
    total_qty       DECIMAL(16,4),
    remark          VARCHAR(512),
    status          SMALLINT     NOT NULL DEFAULT 2,
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted  BOOLEAN      NOT NULL DEFAULT FALSE
);

CREATE TABLE t_outsourcing_return_item (
    id              BIGSERIAL PRIMARY KEY,
    return_id       BIGINT       NOT NULL REFERENCES t_outsourcing_return(id),
    material_id     BIGINT       NOT NULL REFERENCES t_material(id),
    quantity        DECIMAL(16,4) NOT NULL,
    remark          VARCHAR(256)
);

-- 7.3 外协费用登记
CREATE TABLE t_outsourcing_fee (
    id              BIGSERIAL PRIMARY KEY,
    tenant_id       BIGINT       NOT NULL REFERENCES t_tenant(id),
    fee_no          VARCHAR(32)  NOT NULL,
    supplier_id     BIGINT       NOT NULL REFERENCES t_supplier(id),
    process_id      BIGINT       REFERENCES t_process(id),
    fee_date        DATE         NOT NULL,
    total_amount    DECIMAL(16,2) NOT NULL,     -- 总加工费
    settle_method   VARCHAR(32),                -- 按工单/按重量/按数量
    is_allocated    BOOLEAN      NOT NULL DEFAULT FALSE,  -- 是否已分摊
    remark          VARCHAR(512),
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted  BOOLEAN      NOT NULL DEFAULT FALSE
);

-- 7.4 ★ 外协费用分摊记录（核心差异化：一张费用单按工单数量/重量自动分摊）
CREATE TABLE t_outsourcing_fee_allocation (
    id              BIGSERIAL PRIMARY KEY,
    tenant_id       BIGINT       NOT NULL REFERENCES t_tenant(id),
    fee_id          BIGINT       NOT NULL REFERENCES t_outsourcing_fee(id),
    order_id        BIGINT       NOT NULL REFERENCES t_production_order(id),
    ratio           DECIMAL(8,6) NOT NULL,   -- 分摊比例
    amount          DECIMAL(16,2) NOT NULL,  -- 分摊金额
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);


-- ============================================================================
-- 第八部分：模具管理（独立模块）
-- ============================================================================

CREATE TABLE t_mold (
    id              BIGSERIAL PRIMARY KEY,
    tenant_id       BIGINT       NOT NULL REFERENCES t_tenant(id),
    mold_code       VARCHAR(32)  NOT NULL,
    mold_name       VARCHAR(64)  NOT NULL,
    product_id      BIGINT       REFERENCES t_product(id),
    type            VARCHAR(32),              -- DIE / PUNCH / FIXTURE
    warning_stroke  BIGINT       NOT NULL DEFAULT 10000,   -- 预警冲次
    max_stroke      BIGINT       NOT NULL DEFAULT 50000,
    current_stroke  BIGINT       NOT NULL DEFAULT 0,       -- 累计冲次
    status          SMALLINT     NOT NULL DEFAULT 1,   -- 1=正常 2=维修中 3=停用 4=报废
    location        VARCHAR(128),
    purchase_date   DATE,
    remark          VARCHAR(512),
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted  BOOLEAN      NOT NULL DEFAULT FALSE
);
CREATE INDEX idx_mold_status ON t_mold(tenant_id, status);

-- 模具领用/归还
CREATE TABLE t_mold_usage (
    id              BIGSERIAL PRIMARY KEY,
    tenant_id       BIGINT       NOT NULL REFERENCES t_tenant(id),
    mold_id         BIGINT       NOT NULL REFERENCES t_mold(id),
    order_id        BIGINT       REFERENCES t_production_order(id),
    user_id         BIGINT       REFERENCES t_user(id),
    check_out_at    TIMESTAMP    NOT NULL,
    check_in_at     TIMESTAMP,
    stroke_added    BIGINT       DEFAULT 0,     -- 归还时登记冲次增量
    remark          VARCHAR(256),
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted  BOOLEAN      NOT NULL DEFAULT FALSE
);

-- 模具修模记录
CREATE TABLE t_mold_repair (
    id              BIGSERIAL PRIMARY KEY,
    tenant_id       BIGINT       NOT NULL REFERENCES t_tenant(id),
    mold_id         BIGINT       NOT NULL REFERENCES t_mold(id),
    repair_date     DATE         NOT NULL,
    repair_content  VARCHAR(512) NOT NULL,
    repair_cost     DECIMAL(12,2),
    done_at         TIMESTAMP,
    remark          VARCHAR(256),
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted  BOOLEAN      NOT NULL DEFAULT FALSE
);

-- 模具保养计划
CREATE TABLE t_mold_maintenance (
    id              BIGSERIAL PRIMARY KEY,
    tenant_id       BIGINT       NOT NULL REFERENCES t_tenant(id),
    mold_id         BIGINT       NOT NULL REFERENCES t_mold(id),
    plan_date       DATE,
    plan_stroke     BIGINT,               -- 达到多少冲次保养
    content         VARCHAR(512),
    status          SMALLINT     NOT NULL DEFAULT 1,   -- 1=待办 2=已完成 3=跳过
    done_at         TIMESTAMP,
    remark          VARCHAR(256)
);


-- ============================================================================
-- 第九部分：质量
-- ============================================================================

CREATE TABLE t_qc_order (
    id              BIGSERIAL PRIMARY KEY,
    tenant_id       BIGINT       NOT NULL REFERENCES t_tenant(id),
    qc_no           VARCHAR(32)  NOT NULL,
    order_id        BIGINT       NOT NULL REFERENCES t_production_order(id),
    qc_type         VARCHAR(16)  NOT NULL,   -- FIRST / PATROL / FINAL
    sample_qty      DECIMAL(16,4) NOT NULL,
    pass_qty        DECIMAL(16,4),
    defect_qty      DECIMAL(16,4),
    inspector_id    BIGINT       REFERENCES t_user(id),
    qc_time         TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    result          SMALLINT,                 -- 1=合格 2=不合格 3=让步接收
    remark          VARCHAR(512),
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted  BOOLEAN      NOT NULL DEFAULT FALSE
);

CREATE TABLE t_defect_record (
    id              BIGSERIAL PRIMARY KEY,
    tenant_id       BIGINT       NOT NULL REFERENCES t_tenant(id),
    qc_order_id     BIGINT       REFERENCES t_qc_order(id),
    order_id        BIGINT       REFERENCES t_production_order(id),
    defect_reason_id BIGINT      REFERENCES t_defect_reason(id),
    defect_desc     VARCHAR(256),
    defect_qty      DECIMAL(16,4) NOT NULL,
    image_urls      TEXT,                     -- JSON 数组
    reporter_id     BIGINT       REFERENCES t_user(id),
    report_time     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    -- 追溯预埋字段
    batch_no        VARCHAR(64),
    sn_code         VARCHAR(64),              -- 序列号预埋
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted  BOOLEAN      NOT NULL DEFAULT FALSE
);

CREATE TABLE t_rework_order (
    id              BIGSERIAL PRIMARY KEY,
    tenant_id       BIGINT       NOT NULL REFERENCES t_tenant(id),
    rework_no       VARCHAR(32)  NOT NULL,
    defect_record_id BIGINT      NOT NULL REFERENCES t_defect_record(id),
    order_id        BIGINT       NOT NULL REFERENCES t_production_order(id),
    rework_qty      DECIMAL(16,4) NOT NULL,
    rework_process  VARCHAR(64),
    due_date        DATE,
    status          SMALLINT     NOT NULL DEFAULT 1,
    remark          VARCHAR(512)
);

CREATE TABLE t_scrap_order (
    id              BIGSERIAL PRIMARY KEY,
    tenant_id       BIGINT       NOT NULL REFERENCES t_tenant(id),
    scrap_no        VARCHAR(32)  NOT NULL,
    defect_record_id BIGINT      REFERENCES t_defect_record(id),
    order_id        BIGINT       REFERENCES t_production_order(id),
    scrap_qty       DECIMAL(16,4) NOT NULL,
    reason          VARCHAR(256),
    status          SMALLINT     NOT NULL DEFAULT 1,
    remark          VARCHAR(512)
);


-- ============================================================================
-- 第十部分：成本管理（独立模块）
-- ============================================================================

-- 10.1 工单成本归集（★ 核心差异化：每张工单真实成本）
CREATE TABLE t_order_cost (
    id              BIGSERIAL PRIMARY KEY,
    tenant_id       BIGINT       NOT NULL REFERENCES t_tenant(id),
    order_id        BIGINT       NOT NULL REFERENCES t_production_order(id),
    -- 直接材料（按实际领料 + 余料回冲）
    material_cost   DECIMAL(16,2) NOT NULL DEFAULT 0,
    -- 直接外协加工费（来自分摊表汇总）
    outsource_cost  DECIMAL(16,2) NOT NULL DEFAULT 0,
    -- 直接人工（按报工 * 工序单价 汇总）
    labor_cost      DECIMAL(16,2) NOT NULL DEFAULT 0,
    -- 分摊制造费用
    mfg_overhead    DECIMAL(16,2) NOT NULL DEFAULT 0,
    -- 合计
    total_cost      DECIMAL(16,2) NOT NULL DEFAULT 0,
    -- 收入（来自销售订单明细按工单数量比例折算）
    revenue         DECIMAL(16,2) NOT NULL DEFAULT 0,
    -- 毛利 = revenue - total_cost
    gross_profit    DECIMAL(16,2) NOT NULL DEFAULT 0,
    gross_profit_rate DECIMAL(8,4) NOT NULL DEFAULT 0,
    calc_time       TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (tenant_id, order_id)
);

-- 10.2 制造费用（水电、房租等，按规则分摊到工单）
CREATE TABLE t_mfg_overhead (
    id              BIGSERIAL PRIMARY KEY,
    tenant_id       BIGINT       NOT NULL REFERENCES t_tenant(id),
    period          VARCHAR(7)   NOT NULL,   -- 2026-11
    category        VARCHAR(32)  NOT NULL,   -- ELECTRICITY / WATER / RENT / OTHER
    amount          DECIMAL(16,2) NOT NULL,
    allocate_rule   VARCHAR(32)  NOT NULL,   -- HOUR / QTY / COST / EQUAL
    remark          VARCHAR(256),
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted  BOOLEAN      NOT NULL DEFAULT FALSE
);

-- 10.3 制造费用分摊明细
CREATE TABLE t_mfg_overhead_alloc (
    id              BIGSERIAL PRIMARY KEY,
    tenant_id       BIGINT       NOT NULL REFERENCES t_tenant(id),
    overhead_id     BIGINT       NOT NULL REFERENCES t_mfg_overhead(id),
    order_id        BIGINT       NOT NULL REFERENCES t_production_order(id),
    basis_value     DECIMAL(16,4),            -- 分摊基准值
    ratio           DECIMAL(8,6),
    amount          DECIMAL(16,2) NOT NULL
);


-- ============================================================================
-- 第十一部分：绩效工资
-- ============================================================================

CREATE TABLE t_wage_record (
    id              BIGSERIAL PRIMARY KEY,
    tenant_id       BIGINT       NOT NULL REFERENCES t_tenant(id),
    period          VARCHAR(7)   NOT NULL,
    user_id         BIGINT       NOT NULL REFERENCES t_user(id),
    order_id        BIGINT       REFERENCES t_production_order(id),
    process_id      BIGINT       REFERENCES t_process(id),
    finish_qty      DECIMAL(16,4) NOT NULL,
    unit_price      DECIMAL(10,4) NOT NULL,
    amount          DECIMAL(16,2) NOT NULL,
    remark          VARCHAR(256)
);


-- ============================================================================
-- 第十二部分：字典 & 附件
-- ============================================================================

CREATE TABLE t_dict (
    id          BIGSERIAL PRIMARY KEY,
    tenant_id   BIGINT       NOT NULL REFERENCES t_tenant(id),
    dict_code   VARCHAR(32)  NOT NULL,
    dict_name   VARCHAR(64)  NOT NULL,
    item_code   VARCHAR(32)  NOT NULL,
    item_name   VARCHAR(64)  NOT NULL,
    sort_order  INT          DEFAULT 0,
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted  BOOLEAN      NOT NULL DEFAULT FALSE
);

CREATE TABLE t_attachment (
    id          BIGSERIAL PRIMARY KEY,
    tenant_id   BIGINT       NOT NULL REFERENCES t_tenant(id),
    biz_type    VARCHAR(32)  NOT NULL,        -- ORDER / QC / REPORT / DESIGN
    biz_id      BIGINT       NOT NULL,
    file_name   VARCHAR(256) NOT NULL,
    file_url    VARCHAR(512) NOT NULL,
    file_size   BIGINT,
    uploader_id BIGINT       REFERENCES t_user(id),
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);


-- ============================================================================
-- 第十三部分：流转日志（工单 & 外协 & 质量）
-- ============================================================================

CREATE TABLE t_flow_log (
    id            BIGSERIAL PRIMARY KEY,
    tenant_id     BIGINT       NOT NULL REFERENCES t_tenant(id),
    biz_type      VARCHAR(32)  NOT NULL,   -- 单据类型，取值见 FlowBizTypeEnum（如 PRODUCTION_ORDER / SALES_ORDER）
    biz_id        BIGINT       NOT NULL,
    biz_no        VARCHAR(64),             -- 单据编号快照，便于日志直接展示无需回查主表
    action        VARCHAR(64)  NOT NULL,   -- 动作编码，取值见 FlowActionEnum（如 CREATE / START / FINISH）
    content       VARCHAR(512),            -- 动作说明（变更摘要）
    from_status   VARCHAR(32),             -- 变更前状态码，无状态变更时为空
    to_status     VARCHAR(32),             -- 变更后状态码，无状态变更时为空
    operator_id   BIGINT       REFERENCES t_user(id),  -- 操作人ID；系统自动操作时为 NULL
    operator_name VARCHAR(64),             -- 操作人姓名快照，防止改名/离职后无法追溯
    operator_type SMALLINT     NOT NULL DEFAULT 1,     -- 操作来源：1=人工 2=系统 3=定时任务
    created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted    BOOLEAN      NOT NULL DEFAULT FALSE
);
CREATE INDEX idx_flow_log ON t_flow_log(tenant_id, biz_type, biz_id, created_at DESC);


-- ============================================================================
-- 第十四部分：智能助手（功能开关）
-- ============================================================================

CREATE TABLE t_ai_chat (
    id          BIGSERIAL PRIMARY KEY,
    tenant_id   BIGINT       NOT NULL REFERENCES t_tenant(id),
    user_id     BIGINT       REFERENCES t_user(id),
    question    TEXT          NOT NULL,
    answer      TEXT,
    model       VARCHAR(32),
    token_used  INT,
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);


-- ============================================================================
-- 第十五部分：站内消息通知中心（发件箱 + 收件箱分离）
-- 说明：与 src/main/resources/db/migration/V4__notify_center.sql 结构一致；
--       消息内容只存一份（发件箱），已读/已办按人隔离（收件箱）。
-- ============================================================================

-- 消息主体（发件箱）
CREATE TABLE t_notify_message (
    id           BIGSERIAL    PRIMARY KEY,
    tenant_id    BIGINT       NOT NULL REFERENCES t_tenant(id),
    category     VARCHAR(16)  NOT NULL,                 -- 分类：TODO待办/ALERT预警/BUSINESS业务动态/SYSTEM系统公告
    level        VARCHAR(8)   NOT NULL DEFAULT 'P2',    -- 优先级：P0紧急/P1重要/P2普通
    title        VARCHAR(128) NOT NULL,                 -- 消息标题
    content      VARCHAR(512),                          -- 消息正文（列表页按 LEFT(content,60) 截断展示）
    biz_type     VARCHAR(32),                           -- 关联业务单据类型，取值见 NotifyBizTypeEnum
    biz_id       BIGINT,                                -- 关联业务单据ID
    biz_no       VARCHAR(64),                           -- 关联业务单据编号快照
    route        VARCHAR(128),                          -- 前端跳转路由（绝对路径），为空表示无跳转
    sender_id    BIGINT       REFERENCES t_user(id),    -- 发送人ID；系统自动产生时为 NULL
    sender_name  VARCHAR(64),                           -- 发送人姓名快照，系统消息为「系统」
    dedup_key    VARCHAR(160) NOT NULL,                 -- 去重键：分类:事件码:业务对象:时间粒度
    created_at   TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at   TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted   BOOLEAN      NOT NULL DEFAULT FALSE
);
-- 去重唯一索引：仅对未删除行生效，保证同一事件在租户内不重复落库
CREATE UNIQUE INDEX uk_notify_message_dedup ON t_notify_message (tenant_id, dedup_key) WHERE is_deleted = FALSE;

-- 收件箱：每个收件人一行，已读/已办按人隔离
CREATE TABLE t_notify_inbox (
    id            BIGSERIAL   PRIMARY KEY,
    tenant_id     BIGINT      NOT NULL REFERENCES t_tenant(id),
    message_id    BIGINT      NOT NULL REFERENCES t_notify_message(id),  -- 消息主体ID
    receiver_id   BIGINT      NOT NULL REFERENCES t_user(id),           -- 收件人ID
    receiver_role VARCHAR(16),                          -- 命中角色编码（按角色投递时写入）
    category      VARCHAR(16) NOT NULL,                 -- 分类冗余自消息主体，用于单表索引过滤
    level         VARCHAR(8)  NOT NULL DEFAULT 'P2',    -- 优先级冗余自消息主体
    read_flag     BOOLEAN     NOT NULL DEFAULT FALSE,   -- 是否已读
    read_time     TIMESTAMP,                            -- 已读时间
    handle_status VARCHAR(16) NOT NULL DEFAULT 'NONE',  -- 处理状态：NONE无需处理/PENDING待处理/HANDLED已办
    handle_time   TIMESTAMP,                            -- 处理（已办）时间
    created_at    TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted    BOOLEAN     NOT NULL DEFAULT FALSE
);
-- 同一消息对同一人只保留一行（未删除），保证重复投递幂等
CREATE UNIQUE INDEX uk_notify_inbox        ON t_notify_inbox (tenant_id, receiver_id, message_id) WHERE is_deleted = FALSE;
-- 「我的未读」角标与未读列表
CREATE INDEX idx_notify_inbox_unread       ON t_notify_inbox (tenant_id, receiver_id, read_flag, created_at DESC);
-- 按分类过滤的列表/全部已读
CREATE INDEX idx_notify_inbox_cate         ON t_notify_inbox (tenant_id, receiver_id, category, created_at DESC);
