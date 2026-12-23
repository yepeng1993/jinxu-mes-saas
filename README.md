# 金序五金摩配冲压生产管理 MES 系统

面向**五金、摩配、冲压**行业的制造执行系统（MES），覆盖销售接单 → 生产排产 → 车间报工 → 库存流转 → 采购委外 → 质量管控 → 模具管理 → 成本核算与计件工资的全业务链路。基于 Spring Boot 3 + Vue 3 + PostgreSQL 的多租户 SaaS 架构。

## 功能模块

| 模块 | 说明 |
|---|---|
| 系统登录与权限 | 多租户登录、角色授权、菜单过滤 |
| 基础主数据 | 客户、供应商、物料、产品、仓库、工艺路线、BOM |
| 销售订单 | 接单、审核、交付跟踪 |
| 生产工单与报工 | 排产、工单下达、按工序报工、进度跟踪 |
| 库存管理 | 入库、出库、台账、可用库存、盘点、流水 |
| 采购与委外 | 采购订单、采购入库、委外发料/回料/费用 |
| 质量管理 | 质检单、不良记录、不良原因归类 |
| 模具管理 | 模具档案、修模记录、领用归还 |
| 成本与工资 | 订单成本、毛利、计件工资自动核算 |
| 套料与报价 | 图纸解析、套料排版、材料预算、报价生成 |
| 报表与看板 | 生产报表、库存报表、经营看板 |

## 技术栈

- **后端**：Spring Boot 3.4 / Java 17 / MyBatis-Plus / Sa-Token / PostgreSQL 16 / Redis
- **前端**：Vue 3 / Vite / Element Plus / Pinia
- **部署**：Docker Compose + Nginx 反向代理
- **能力插件**：套料排版、材料预算（独立 Python 服务）

## 快速开始

### 前置条件

- Docker Desktop
- 5GB 可用磁盘空间

### 一键启动

```bash
# 在项目根目录执行
bash start.sh all
```

启动完成后：

| 服务 | 地址 |
|---|---|
| 前端后台 | http://localhost |
| 后端接口 | http://localhost:8080/api |
| 接口文档 | http://localhost:8080/api/swagger-ui.html |

### 默认账号

- 租户编码：`metal_demo`
- 用户名：`admin`
- 密码：`123456`

### 单独操作

```bash
bash start.sh db         # 仅启动数据库
bash start.sh backend    # 仅启动后端（需先启动 db）
bash start.sh frontend   # 仅启动前端（需先启动 backend）
bash start.sh down       # 停止全部
bash start.sh reset      # 停止并清空数据卷（慎用）
```

## 目录结构

```
jinxumes/
├── backend/          # Spring Boot 后端
├── frontend/         # Vue 3 前端
├── docker/           # Dockerfile、docker-compose、nginx 配置
├── sql/              # 建表与种子 SQL
└── start.sh          # 一键启动脚本
```

## 开发说明

- 后端热重载：`bash start.sh backend-dev`
- 前端热重载：`bash start.sh frontend-dev`
- 生产构建：参考 `docker/Dockerfile.backend` 与 `docker/Dockerfile.frontend`

## 许可

Copyright © 2026 重庆一颗星商贸有限公司。保留所有权利。
