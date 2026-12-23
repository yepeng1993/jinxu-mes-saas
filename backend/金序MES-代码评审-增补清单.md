# 金序 MES 代码评审 — 增补问题清单

> 定位：**补全原《金序MES-代码评审报告》未覆盖的问题**。
> 审查对象：`/Users/peng/star/jinxumes/backend`（`com.jinxu.mes`，单模块 Maven，207 个 Java 文件，43 个实体，PostgreSQL）。
> 原报告对象：`jinxe-mes`（6 个 Maven 模块 / 40 个 Java 文件 / MySQL）——**两者不是同一套代码**。
> 方法：按「鉴权租户 / 库存并发 / 成本口径 / 通用规范」四域并行审查，关键断言已逐条回读源码核验（证据行号均为实读）。
> 图例：🆕 = 原报告遗漏（本次增补）；⚠️ = 需更正原报告结论；✅ = 原报告已列（仅作确认）。

---

## 一、原报告结论在本工程的适用性更正（先读）

| 原报告结论 | 在本工程的实际情况 |
|---|---|
| ⚠️ P0-2 租户可被 `X-Tenant-Id` 头伪造、缺省回退租户 1 | **不适用**。当前租户由 Sa-Token 会话在服务端派生（`AuthController` 登录时 `StpUtil.getSession().set("tenantId", …)`），请求头无法伪造。但等价风险见 **X-2**。 |
| ✅ P0-1 库存唯一键含可空列 | **成立**。`t_stock` 唯一键 `(tenant_id, warehouse_id, location_id, material_id, batch_no)` 含可空的 `location_id/batch_no`，PostgreSQL 默认 NULLS DISTINCT，NULL 时不生效。 |
| ⚠️ P1-4「无 StockService / 库存无单据层」 | **不成立**。已存在只读 `StockService`（实时库存查询）+ `StockInService`/`StockOutService`（完整单据层）。 |
| ⚠️ P0-3 R1 换算外泄 2 处（`MaterialService` 张价→吨价、`RemainderService` 余料估值） | **这两处已不存在**。换算已收敛到 `MaterialDO.tonToSheet/sheetToTon`。但真实残留转移到别处，见 **X-1**。 |
| ⚠️ P2-3 `created_by` 固定写 0 | **不成立**。当前写登录用户 ID（`currentUserId()` 取 `StpUtil`），取不到时为 `null`；但审计字段体系仍不完整，见 **X-20**。 |
| ✅ 配置未拆 profile | 成立（`application.yml` 默认 `dev`，无 `application-prod.yml`）。 |

---

## 二、增补问题清单（🆕 原报告未覆盖）

### P0 — 数据正确性 / 安全底座

**X-1 🆕 余料估值换算用内联 SQL，未收口唯一口径（R1 红线真实残留）**
- 证据：`service/OrderCostService.java:226`、`:296` —— `(r.weight_kg / 1000 * COALESCE(m.unit_price,0))`，直接内联 kg→吨换算。
- 后果：kg→吨、张价↔吨价口径与 `MaterialDO` 分叉；改单价/改密度后两处口径不一致，毛利失真。
- 修复：在 `MaterialDO` 抽 `remnantValue(weightKg, tonPrice)`，SQL 改调或改为内存计算。
- 报告已覆盖：否（报告指的是另两处，均已消失）。

**X-2 🆕 未启用 `TenantLineInnerInterceptor`，租户隔离全靠人工手写**
- 证据：`config/MybatisPlusConfig.java:26-30` 只注册了 `PaginationInnerInterceptor`；全工程 Grep 无 `TenantLineInnerInterceptor` 命中。
- 后果：所有 Mapper 查询/写入的租户条件都必须开发者手写，**任何一处漏写即跨租户读写**（X-4 即由此产生）。
- 修复：引入 `TenantLineInnerInterceptor` 并显式配置 `IGNORE_TABLES`，或在 DAO 层强制统一构造租户条件。
- 报告已覆盖：否。

**X-3 🆕 入库库存累加无锁，与出库不对称**
- 证据：`service/StockInService.java:234` 调 `findStock`（`:324-333`，**无 `FOR UPDATE`**）先查后改；行不存在则 INSERT、存在则按旧值重算均价。而 `StockOutService` 用的是 `findStockForUpdate`（**带 `FOR UPDATE`**）。
- 后果：并发入库同一物料 → 库存少计 / 均价错算；叠加 P0-1 唯一键失效，可产生重复库存行。
- 修复：库存增减统一改原子 SQL（`INSERT … ON CONFLICT DO UPDATE` 或 `UPDATE … WHERE qty>=?` 校验影响行数），出入库共用加锁路径。
- 报告已覆盖：部分（唯一键含可空列已覆盖；“入库无锁/重复行”为新增）。

### P1 — 越权 / 一致性 / 可爆破

**X-4 🆕 基础资料删除接口跨租户越权（IDOR）**
- 证据：`service/CustomerService.java:96`、`ProductService.java:97`、`WarehouseService.java:96`、`ProcessService.java:96`、`SupplierService.java:96` 均为 `xxxMapper.deleteById(id)`，**无租户归属校验**（同类的 `save`/`getById` 都做了归属校验，唯 `delete` 漏了）。叠加 X-2 无租户插件。
- 后果：租户 A 用户对 `/api/basic/customer/{id}` 传租户 B 主键，只要 B 记录在 A 租户下无引用，即可逻辑删除他人数据。
- 修复：删除前 `selectById` 校验 `tenantId` 归属，或统一引入租户插件。
- 报告已覆盖：否。

**X-5 🆕 全站只有认证、没有授权**
- 证据：`AuthController.java:97` 已把 `roleType`（ADMIN/WORKER…）写入会话，但全工程 Grep `SaCheckRole|SaCheckPermission|hasRole|checkRole` **零命中**；仅少数 Controller 带 `@FeatureEnabled`。
- 后果：任意登录用户（含 WORKER）可调用基础资料增删、成本核算、外协费用等管理员接口。
- 修复：管理类接口加角色/权限注解，或在拦截器按 `roleType` 做路由级授权。
- 报告已覆盖：否。

**X-6 🆕 登录接口无限流 / 无失败锁定，可爆破**
- 证据：`AuthController.java:41-106` 登录流程无失败计数、无锁定、无验证码；`application.yml` 的 `sa-token` 段亦无失败锁定配置。
- 后果：可对固定 `tenantCode+username` 无限次试密码。
- 修复：接入 Sa-Token 失败计数/账号锁定或 Redis 计数封禁。
- 报告已覆盖：否。

**X-7 🆕 入库数量缺正数校验，可负数入库制造负库存**
- 证据：`service/StockInService.java:100-156` `create` 全程无 `quantity>0` 校验；`StockInItemDTO` 无约束；`increaseStock` 无库存下限判断；PDA 入库走同一路径。
- 后果：负数入库直接扣减现有库存、均价错乱。
- 修复：明细校验 `quantity>0`、`unitCost>=0`（DTO 加 `@DecimalMin`）。
- 报告已覆盖：否。

**X-8 🆕 单号生成并发重复，且 `doc_no` 无唯一约束兜底**
- 证据：`StockInService.java:340-364`、`StockOutService.java:307-330` 均「读 `current_seq` → `updateById`」先查后改；DDL 中 `t_stock_in/t_stock_out` 的 `doc_no` **无唯一索引**。
- 后果：并发建单产生重复单号，入库/出库单可重号。
- 修复：`doc_no` 加唯一约束，序号改 `UPDATE … RETURNING` 原子自增。
- 报告已覆盖：否。

**X-9 🆕 领料不回写余料状态，余料可重复领用**
- 证据：`entity/StockOutItemDO.java:25` 定义了 `remnantId`，但 `StockOutItemDTO` 无该字段、`StockOutAssembler` 不映射、`StockOutService.create` 从不赋值；`RemnantService.markUsed`（`:181`）全工程**无任何调用方**。
- 后果：`t_remnant.status/used_by_out_id` 永不更新，同一余料可被反复领用。
- 修复：领料含余料时校验状态并调用 `markUsed` 标记已用。
- 报告已覆盖：否（报告提「余料与领料未联动」，此为具体落点）。

**X-10 🆕 出入库无幂等，重复提交重复扣减**
- 证据：`StockInController`/`StockOutController` 的 `POST /stock-in`、`/stock-out` 无幂等键、无唯一约束，`create` 每次生成新单据。
- 后果：网络重试/连点导致重复入库或重复出库。
- 修复：接口加幂等键（客户端请求号 + 唯一约束）。
- 报告已覆盖：否。

**X-11 🆕 成本计算静默吞异常，成本/收入会静默变 0**
- 证据：`service/OrderCostService.java:303-306`、`:353-356` —— `catch (Exception e) { return BigDecimal.ZERO; }`。
- 后果：SQL 一旦出错（如除零、字段变更），材料成本或收入变 0，毛利静默失真且无告警。
- 修复：只捕获可预期异常并打日志/告警，禁止吞成 0。
- 报告已覆盖：否。

**X-12 🆕 毛利率未 ×100，与注释口径矛盾**
- 证据：`OrderCostService.java:30` 注释「毛利率 = 毛利 / 收入 × 100%」，但 `:75-76` 代码 `grossProfit.divide(revenue, 4, HALF_UP)` **未 ×100**。
- 后果：报表显示 0.25 而非 25%，前端与财务口径不一致。
- 修复：统一口径（代码或注释二选一，建议 ×100 存百分数）。
- 报告已覆盖：否。

**X-13 🆕 收入计算分母 `si.quantity=0` 除零被吞**
- 证据：`OrderCostService.java:347` `LEAST(po.finished_qty, si.quantity) / si.quantity`，`si.quantity=0` 时除零，被 X-11 的 catch 吞为 0。
- 修复：SQL 加 `NULLIF(si.quantity,0)` 并显式处理 0 收入。
- 报告已覆盖：否。

**X-14 🆕 余料回冲口径与领料不一致，且追溯改写历史成本**
- 证据：`OrderCostService.java:229`、`:299` 回冲仅取 `r.status = 1`，用 `m.unit_price`（当前参考吨价）；而领料扣减用 `t_stock.avg_unit_cost`。余料被领用/报废后重算（`/order-cost/recalc-all` 可反复触发），回冲消失、材料成本反向增加。
- 后果：同一工单历史毛利可被追溯改写；两处计价口径不一致。
- 修复：余料与领料共用同一计价基准；成本快照化，禁止事后改写。
- 报告已覆盖：部分（报告提「余料与领料未联动」）。

**X-15 🆕 全局异常未覆盖 404/405/越权，一律 500**
- 证据：`common/exception/GlobalExceptionHandler.java:55-59` 仅 `@ExceptionHandler(Exception.class)` 兜底 `R.fail(R.ERROR, SYSTEM_BUSY)`；无 `NoResourceFoundException`/`HttpRequestMethodNotSupportedException`/`AccessDeniedException` 处理。
- 后果：路径不存在、方法不支持、鉴权失败一律返回「系统繁忙」500，语义错误且掩盖问题。
- 修复：补 404/405/403 三类 handler。
- 报告已覆盖：否。

**X-16 🆕 分页参数无上限、无正数校验**
- 证据：`controller/BasicController.java:112-114` `@RequestParam(defaultValue="20") long pageSize` 直接入 `Page.of()`；`MybatisPlusConfig` 未设 `maxLimit`；全局无 `@Min/@Max`。
- 后果：`pageSize` 传超大值可绕过保护、全表返回打爆内存。
- 修复：`PaginationInnerInterceptor` 设 `maxLimit`，分页参数加 `@Min(1)` 与上限。
- 报告已覆盖：否。

### P2 — 规范 / 可维护性 / 加固

**X-17 🆕 CORS 通配源 + 允许携带凭证**：`config/WebConfig.java:42-45` `allowedOriginPatterns("*")` + `allowCredentials(true)`，任意站点可携带凭证跨域。修复：改用白名单源或关闭 `allowCredentials`。
**X-18 🆕 生产环境打印全量 SQL**：`application.yml:52` `log-impl: StdOutImpl`、`:102` `com.jinxu.mes: debug`，未随 profile 关闭，泄露业务数据。修复：仅 dev 开。
**X-19 🆕 校验异常原文回传前端**：`GlobalExceptionHandler.java:47,52` 直接返回 `e.getMessage()`，含内部类名/字段路径。修复：返回固定文案 + 记日志。
**X-20 🆕 审计字段体系不完整**：`entity/BaseDO.java` 无 `createdBy/updatedBy`；`created_by` 靠各 Service 手工写 `StpUtil`，异常时为 `null`（`StockInService:376-382`）。修复：统一 `MetaObjectHandler` 填充。
**X-21 🆕 基础资料 5 套 Service 结构重复 + Controller 越层**：`Customer/Supplier/Warehouse/Process/Product` 五套 Service 的 page/getById/save/delete 完全同构；`BasicController.java:58-69` 直接注入 5 个 Mapper 做列表。修复：抽泛型模板。
**X-22 🆕 显式 `SELECT *` / 无 `LIMIT` 全表查**：`mapper/RemnantMapper.java:20` `SELECT * FROM t_remnant`；`BasicController.java:76-105` `selectList` 无分页上限。修复：显式列名 + 分页。
**X-23 🆕 作废状态语义错误**：`StockInService.java:179`、`StockOutService.java:215` `cancel` 置 `status=1`（DDL 注释 `1=草稿`），无「作废」态；且 `create` 直接落 `status=2`，无草稿态。
**X-24 🆕 库存对平口径与注释不符**：`StockFlowService.reconcile:71-108` 仅做全局 SUM 比对，非注释所述按 (仓库/库位/物料/批次) 分组，跨组盈亏可互相抵消。
**X-25 🆕 外协出入库定位不稳**：`OutsourcingIssueService.java:280-287`、`OutsourcingReturnService.java:330-337` 以 `ORDER BY quantity DESC FOR UPDATE` 取「最大行」，无仓库/批次约束，跨仓扣减语义不稳。
**X-26 🆕 异步线程不传递租户上下文**：`JinxuMesApplication.java:15` 已 `@EnableAsync`，而 `TenantContext` 是裸 `ThreadLocal`，无 `TaskDecorator`。当前无 `@Async/@Scheduled` 方法，属**潜在**风险；一旦新增异步即抛异常或写空租户。
**X-27 🆕 魔法值 / 单字母命名**：`StockInService.java:123` 硬编码状态 `2`、`:111` `"PURCHASE"`；Service 内 `qw/p/d/s` 等单字母命名，违反阿里规约命名条款。
**X-28 🆕 查询接口带写副作用**：`OrderCostController.java:66` `detail` → 触发 `calcAndSave`（GET 请求写库）。

---

## 三、修复优先级建议

| 优先级 | 条目 | 理由 |
|---|---|---|
| 立即 | X-2、X-3、X-4、X-5 | 跨租户越权 + 并发库存错误，属安全与数据正确性底座 |
| 本轮 | X-1、X-6、X-7、X-8、X-9、X-11、X-12、X-15 | 影响金额正确性与可爆破风险 |
| 计划 | X-10、X-13、X-14、X-16 ~ X-28 | 一致性与规范加固 |

**已知且暂不作为问题处理**：`AuthController.java:71-79` 的密码明文回退分支 —— 属你此前明确要求「先不回退登录逻辑」的保留项，故不计入新增问题（但生产环境应先移除）。

---

## 四、汇总

- 本次增补 **28 条**：P0 3 条、P1 13 条、P2 12 条。
- 其中 **需更正原报告** 5 条（因原报告评审的是另一套代码 `jinxe-mes`）。
- 已核验为**真实成立**的原报告项：P0-1 库存唯一键含可空列、配置未拆 profile。
- 已确认**在当前工程不成立**的原报告项：P0-2 租户头伪造、P1-4 无 StockService、P2-3 createBy=0、P0-3 所指换算外泄两处。
