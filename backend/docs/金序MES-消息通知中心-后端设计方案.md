# 金序 MES · 站内消息通知中心 后端设计方案

> 目标：把「需要人管的事」主动推到人面前，而不是等人去翻单据。一期只做站内闭环（铃铛角标 + 通知列表 + 已读/已办），不引入外部触达通道。
>
> 状态：v1 定稿，核心决策已确认（见第十一章）。前端铃铛与通知页已按本文第六章契约用 Mock 实现完毕，后端按契约落地后前端仅需替换一行 import。

---

## 一、设计目标与范围

| 项 | 一期范围 | 说明 |
|---|---|---|
| 站内消息投递 | ✅ | 待办、预警、业务动态、系统公告四类 |
| 未读角标 | ✅ | 顶栏铃铛，>99 显示 99+ |
| 已读 / 全部已读 / 已办 | ✅ | 已办用于「待办」类形成闭环 |
| 待办直达业务页 | ✅ | 消息携带 `route`，点击跳转对应单据页 |
| 消息去重与合并 | ✅ | 同一事件的重复触发不刷屏 |
| 定时扫描类预警 | ✅ | 安全库存、模具冲次/保养、交期超期等无写入点的事件 |
| 外部触达（企微/钉钉/短信/邮件） | ❌ 二期 | 项目当前无 `starter-mail`、无 WebSocket 依赖 |
| 实时推送（SSE / WebSocket） | ❌ 二期 | 一期用前端轮询（现为进入布局 + 离开通知页时拉取） |
| 可配置规则引擎（`t_notify_rule`） | ❌ 二期 | 一期规则硬编码在发送方，见第五章 |

> **一期上线范围（已确认）**：先只接 `SYSTEM` 公告 + 定时扫描预警，观察一天角标数量是否合理；业务待办（`TODO`）与业务动态（`BUSINESS`）在角标表现稳定后按周逐步接入。四类消息的清单与投递规则本期一次性设计到位（第二章），接入只是打开开关，不改表结构。

---

## 二、消息分类归纳（核心）

### 2.1 归纳原则：按「要不要我动手」切分，而不是按业务模块切分

按模块（销售/采购/生产）切分的问题：同一件事会散落在多个入口，用户看到的是一堆目录，而不是一个待办清单。真正好用的归纳维度是**「我现在要不要管」**：

| 分类编码 | 名称 | 判据（能否归入的关键） | 计入角标 | 需要闭环 | 可批量清理 |
|---|---|---|---|---|---|
| `TODO` | 待办 | 必须由「我」发起/审批/确认，不做则流程卡住 | ✅ | ✅ 有「已办」态 | ❌ 只能逐条办 |
| `ALERT` | 预警 | 系统算出来的风险，不需审批但需关注（超期/超限/低于安全库存） | ✅ | ❌ 处理即消失 | ✅ |
| `BUSINESS` | 业务动态 | 我经手的单据产生的流转结果，知会性质 | ❌（可选） | ❌ | ✅ |
| `SYSTEM` | 系统公告 | 与具体业务无关的平台级消息（版本、维护、账号安全、租户到期） | ✅ | ❌ | ✅ |

> 关键取舍：**`BUSINESS` 默认不计入角标**（可配置为计入）。若把「每次报工、每次库存变动」都算进未读，角标会瞬间变成 999+ 从而完全失去信号价值——角标只应该代表「等着我处理的事」。

### 2.2 优先级规则（决定列表排序与视觉强调）

| 级别 | 含义 | 判定规则 | 前端表现 |
|---|---|---|---|
| `P0` | 紧急 | 已超期 / 已超限 / 影响账号安全 / 影响交期 | 红色「紧急」标签，列表置顶 |
| `P1` | 重要 | 临近阈值（剩余 ≤1 天、冲次达 95%、低于安全库存） | 橙色「重要」标签 |
| `P2` | 普通 | 常规待办、业务动态、公告 | 灰色「普通」标签 |

排序规则：`category 权重（TODO > ALERT > BUSINESS > SYSTEM）→ level 权重 → created_at DESC`。前端现按时间倒序展示，后端接入后可改为该复合排序。

### 2.3 准入标准（哪些消息「不放进来」）

一条消息进入通知中心需同时满足三条，否则请放报表而不要放铃铛：

1. **可执行**：收到后有明确的下一步动作（去审批 / 去补料 / 去看详情）；
2. **有时效**：过期不处理会产生后果（卡单、断料、停线）；
3. **与我相关**：收件人是"该管这件事的人"（责任人 / 审批人 / 对应角色），而非全员。

反面清单（明确不做）：每一次报工、每一次库存增减、每一次单据保存、报表统计类提醒、营销类推送。

### 2.4 消息清单与投递矩阵

> 收件人写法：`人:责任人` = 单据上的责任人/创建人；`角色:XXX` = 该租户下 `roleType` 命中的用户（`ADMIN/INTERNAL/WAREHOUSE/ENGINEER/WORKER/BOSS`）；`全员` = 租户内所有启用用户。

#### 待办类（TODO）

| 事件 | 触发点（现有代码位置） | 收件人 | 级别 | 跳转 route |
|---|---|---|---|---|
| 生产工单待派工 | 工单下达后 | 角色:`ENGINEER` + `ADMIN` | P0 | `/production/order` |
| 销售订单待审核 | 销售订单提交 | 角色:`ADMIN` / `BOSS` | P1 | `/sales/order` |
| 采购订单待审核 | 采购订单提交 | 角色:`ADMIN` / `BOSS` | P1 | `/purchase/order` |
| 质检单待判定 | 质检执行完成 | 人:质检责任人 + 角色:`ENGINEER` | P1 | `/quality/qc` |
| 外协费用待分摊 | 外协费用登记 | 角色:`ADMIN` | P1 | `/outsourcing/fee` |
| 余料待处置 | 余料入库满 30 天 | 角色:`WAREHOUSE` | P2 | `/inventory/remnant` |
| 库存盘点待复核 | 盘点生成差异项 | 角色:`WAREHOUSE` + `ADMIN` | P2 | `/inventory/check` |
| 修模单待确认 | 修模完成 | 角色:`ENGINEER` | P2 | `/mold/repair` |

#### 预警类（ALERT）— 全部由定时扫描产生，见第五章

| 事件 | 判定条件 | 收件人 | 级别 | 跳转 route |
|---|---|---|---|---|
| 工单已超期 | 计划完工时间 < now 且未完工 | 人:工单责任人 + 角色:`ENGINEER` | P0 | `/production/order` |
| 库存低于安全库存 | 现存量 < 安全库存 | 角色:`WAREHOUSE` + `ADMIN` | P0 | `/inventory/stock` |
| 模具冲次接近上限 | 累计冲次 ≥ 上限 × 95% | 角色:`ENGINEER` | P1 | `/mold/list` |
| 模具保养到期 | now − 上次保养 > 保养周期 | 角色:`ENGINEER` | P1 | `/mold/list` |
| 工单交期临近 | 距交期 ≤ 1 天且完工进度 < 70% | 人:工单责任人 + 角色:`ENGINEER` | P1 | `/production/order` |
| 外协超期未回料 | 约定回料日期 < now 且未回料 | 人:外协跟单 + 角色:`ADMIN` | P1 | `/outsourcing/return` |
| 不良率超阈值 | 单工单不良率 > 阈值（默认 5%） | 角色:`ENGINEER` + `ADMIN` | P1 | `/quality/defect` |

> 阈值（交期天数、冲次比例、不良率、余料天数）全部走 `NotifyProperties` 配置，不硬编码。

#### 业务动态类（BUSINESS）

| 事件 | 触发点 | 收件人 | 级别 | 跳转 route |
|---|---|---|---|---|
| 我提交的报工已生效 | 报工保存并自动计件成功 | 人:报工人 | P2 | `/production/report` |
| 工单已完工入库 | 工单完结 | 人:工单责任人 + 角色:`ADMIN` | P2 | `/production/order` |
| 领料出库完成 | 出库单执行完成 | 人:领料申请人 | P2 | `/inventory/stock-out` |
| 采购到货入库 | 到货入库完成 | 人:采购跟单 | P2 | `/purchase/receipt` |
| 送货单已签收 | 签收登记 | 人:销售跟单 + 角色:`BOSS` | P2 | `/sales/delivery` |
| 工资单已生成 | 月度计件工资汇总 | 角色:`ADMIN` + `BOSS` | P2 | `/wage/record` |
| 工单毛利已核算 | 成本归集完成 | 角色:`BOSS` + `ADMIN` | P2 | `/cost/gross-profit` |

#### 系统公告类（SYSTEM）

| 事件 | 触发点 | 收件人 | 级别 | 跳转 route |
|---|---|---|---|---|
| 系统版本更新 | 管理员手动发布 | 全员 | P2 | 无 |
| 计划维护通知 | 管理员手动发布 | 全员 | P1 | 无 |
| 密码修改成功 | 用户改密 | 人:本人 | P0 | 无 |
| 异地登录提醒 | 登录 IP/设备变更 | 人:本人 | P0 | 无 |
| 租户到期提醒 | 定时扫描（SaaS 模式，剩余 ≤30 天） | 角色:`ADMIN` | P1 | 无 |

### 2.5 去重与合并规则（必须做，否则铃铛会被刷爆）

统一用 `dedup_key` 表达「同一个事件」：`{分类}:{事件码}:{业务对象ID}:{时间粒度}`。

| 场景 | dedup_key 示例 | 冲突处理策略 |
|---|---|---|
| 同一模具每天最多提醒一次保养 | `ALERT:MOLD_MAINT:102:20261117` | 去重（DO NOTHING），当天不重复打扰 |
| 同一工单反复超期扫描 | `ALERT:ORDER_OVERDUE:31` | 合并（DO UPDATE：刷新时间 + 内容追加「已超期 N 天」） |
| 同一库存物料反复低于安全库存 | `ALERT:STOCK_LOW:58:20261117` | 去重，按天 |
| 业务待办 | `TODO:ORDER_DISPATCH:31` | 去重；单据被处理后由业务侧调用 `revoke()` 关闭 |

---

## 三、数据模型

### 3.1 表设计（发件箱 + 收件箱分离）

```sql
-- ============ 消息主体（发件箱）：一条消息内容只存一份，多人接收时复用 ============
CREATE TABLE t_notify_message (
    id           BIGSERIAL    PRIMARY KEY,
    tenant_id    BIGINT       NOT NULL,
    category     VARCHAR(16)  NOT NULL,
    level        VARCHAR(8)   NOT NULL DEFAULT 'P2',
    title        VARCHAR(128) NOT NULL,
    content      VARCHAR(512),
    biz_type     VARCHAR(32),
    biz_id       BIGINT,
    biz_no       VARCHAR(64),
    route        VARCHAR(128),
    sender_id    BIGINT,
    sender_name  VARCHAR(64),
    dedup_key    VARCHAR(160) NOT NULL,
    created_at   TIMESTAMP    NOT NULL DEFAULT now(),
    updated_at   TIMESTAMP    NOT NULL DEFAULT now(),
    is_deleted   BOOLEAN      NOT NULL DEFAULT FALSE
);
COMMENT ON TABLE  t_notify_message           IS '站内消息主体表（发件箱，内容只存一份）';
COMMENT ON COLUMN t_notify_message.category  IS '分类：TODO待办/ALERT预警/BUSINESS业务动态/SYSTEM系统公告';
COMMENT ON COLUMN t_notify_message.level     IS '优先级：P0紧急/P1重要/P2普通';
COMMENT ON COLUMN t_notify_message.route     IS '前端跳转路由（绝对路径），为空表示无跳转';
COMMENT ON COLUMN t_notify_message.dedup_key IS '去重键：分类:事件码:业务对象:时间粒度';
CREATE UNIQUE INDEX uk_notify_message_dedup ON t_notify_message (tenant_id, dedup_key) WHERE is_deleted = FALSE;

-- ============ 收件箱：每个收件人一行，已读/已办状态天然按人隔离 ============
CREATE TABLE t_notify_inbox (
    id            BIGSERIAL   PRIMARY KEY,
    tenant_id     BIGINT      NOT NULL,
    message_id    BIGINT      NOT NULL,
    receiver_id   BIGINT      NOT NULL,
    receiver_role VARCHAR(16),
    category      VARCHAR(16) NOT NULL,
    level         VARCHAR(8)  NOT NULL DEFAULT 'P2',
    read_flag     BOOLEAN     NOT NULL DEFAULT FALSE,
    read_time     TIMESTAMP,
    handle_status VARCHAR(16) NOT NULL DEFAULT 'NONE',
    handle_time   TIMESTAMP,
    created_at    TIMESTAMP   NOT NULL DEFAULT now(),
    updated_at    TIMESTAMP   NOT NULL DEFAULT now(),
    is_deleted    BOOLEAN     NOT NULL DEFAULT FALSE
);
COMMENT ON TABLE  t_notify_inbox               IS '站内消息收件箱表';
COMMENT ON COLUMN t_notify_inbox.handle_status IS '处理状态：NONE无需处理/PENDING待处理/HANDLED已办';
COMMENT ON COLUMN t_notify_inbox.category      IS '分类冗余自消息主体，用于单表索引过滤，避免联表';
CREATE UNIQUE INDEX uk_notify_inbox        ON t_notify_inbox (tenant_id, receiver_id, message_id) WHERE is_deleted = FALSE;
CREATE INDEX idx_notify_inbox_unread       ON t_notify_inbox (tenant_id, receiver_id, read_flag, created_at DESC);
CREATE INDEX idx_notify_inbox_cate         ON t_notify_inbox (tenant_id, receiver_id, category, created_at DESC);
```

### 3.2 三个设计取舍及理由

| 取舍 | 结论 | 理由 |
|---|---|---|
| 单表（消息自带收件人）vs 双表（发件箱 + 收件箱） | **双表** | 一条预警要发给 5 个人，单表要写 5 行内容且标题正文重复；双表内容 1 行 + 收件 5 行，且「已读」是收件人属性，放收件箱语义更准。私有化单人场景也不亏（多一次 join 或先查 inbox 再批量取 message）。 |
| `category` / `level` 是否冗余进收件箱 | **冗余** | 列表页最热的查询是「我的未读 + 按分类过滤 + 按时间倒序」，冗余后可走单表覆盖索引，代价是一次写入多两列、无更新风险（消息不可变）。 |
| 写时展开（落 N 行收件箱）vs 读时展开（按角色实时算） | **一期写时展开** | 已读/已办状态天然按人隔离，逻辑最简单。按角色广播的量级 = 单次事件 × 命中人数，中小厂命中人数通常 ≤ 20，写放大可忽略。收件人基数超过 200 时再改读时展开（需引入「已读水位」表，复杂度显著上升，一期不做）。 |

### 3.3 与 `t_flow_log` 的关系（不要混用）

| | `t_flow_log` | 通知中心 |
|---|---|---|
| 语义 | 事实流水，用于事后追溯单据全过程 | 待办/提醒，用于推人行动 |
| 产生方式 | 业务 Service 同事务同步写入，**必然产生** | 按收件人规则选择性产生 |
| 生命周期 | 永久保留 | 已读 90 天后归档清理 |
| 是否可读 | 详情页只读展示 | 铃铛角标 + 列表操作 |

> 结论：通知中心**不复用** `t_flow_log`，但**复用它已验证的写入先例**（见第五章）。

---

## 四、未读数与性能

### 4.1 Redis 结构（沿用项目 `StringRedisTemplate`，不新增 Redis 配置类）

```
Key   : notify:unread:{tenantId}:{userId}     类型: Hash，不设 TTL（未读数是强数据）
Field : TODO | ALERT | BUSINESS | SYSTEM | total
```

| 操作 | 指令 | 说明 |
|---|---|---|
| 投递未读消息 | `HINCRBY key {category} 1` + `HINCRBY key total 1` | 原子递增，`pipeline` 一次往返 |
| 单条已读 | `HINCRBY key {category} -1` + `HINCRBY key total -1` | 兜底 `HDEL` 当值 ≤0 |
| 全部已读 | 按分类 `HINCRBY -N`，或直接 `DEL` key 后回源重建 | 差异项必须按真实条数递减，不能直接清零（否则剩余未读会算错） |
| 冷启动 / key 丢失 | `SELECT category, count(*) ... GROUP BY category` 回源，`HSETNX` 防并发踩踏 | 兜底一致性，不做定时对账 |
| 角标查询 | `HMGET key total` | O(1)，铃铛轮询只打这一个接口 |

> 若某租户 `isSaasMode` 且用户量大导致 Redis key 数量膨胀，可把 `{userId}` 维度改为「按角色维度的共享计数」降级——一期不做，先留注释。

### 4.2 数据库侧

- 列表查询命中 `idx_notify_inbox_unread`（未读 tab）/ `idx_notify_inbox_cate`（分类 tab），均为覆盖最常用过滤路径；
- 分页统一走 MyBatis-Plus 分页插件（已配置 `PaginationInnerInterceptor(POSTGRE_SQL)`，单页上限 200）；
- 严禁 `SELECT *`：列表 VO 只取必要列，正文 `content` 用 `LEFT(content, 60)` 截断（列表页不展示全文）；
- 归档清理：每日 03:00 将「已读且 `created_at` 超过 90 天」的收件箱行逻辑删除，物理删除走月度脚本（先不做）。

---

## 五、消息生成机制（怎么把消息灌进来）

### 5.1 一期：业务 Service 同事务调用（与 `FlowLogService` 先例完全一致）

项目现状事实（已核查）：

- `@EnableAsync` / `@EnableScheduling` 已开，但**全项目零 `ApplicationEvent`、零 `@Async`、零 `@Scheduled` 方法**；
- 操作留痕统一是各业务 Service 手动 `注入 FlowLogService` → 同事务写库（约 20 个 Service 如此）。

因此一期**不引入事件机制**，保持与先例一致：

```java
// 投递入口（service/NotifyService.java），三个方法覆盖全部投递场景
void sendToUser(Long receiverId, NotifySendCmd cmd);          // 精确到人
void sendToRole(String roleType, NotifySendCmd cmd);          // 按角色广播（内部展开为多人）
void sendToUsers(Collection<Long> receiverIds, NotifySendCmd cmd);
void revoke(String dedupKey);                                 // 单据已处理 → 关闭对应待办
```

调用方式（示例，工单下达后）：

```java
// ProductionOrderService 内，与现有 flowLogService 调用同一事务
flowLogService.recordStatus(...);                    // 既有：留痕
notifyService.sendToRole(RoleTypeEnum.ENGINEER.getCode(), NotifySendCmd.builder()
        .category(NotifyCategoryEnum.TODO)
        .level(NotifyLevelEnum.P0)
        .title("生产工单待派工")
        .content("工单 " + order.getOrderNo() + " 已下达，尚未派工到工序")
        .bizType(NotifyBizTypeEnum.PRODUCTION_ORDER.getCode())
        .bizId(order.getId())
        .bizNo(order.getOrderNo())
        .route("/production/order")
        .dedupKey("TODO:ORDER_DISPATCH:" + order.getId())
        .build());
```

收益：业务失败（事务回滚）时消息一并回滚，不会出现「单据没成功却收到了通知」。

### 5.2 定时扫描（预警类唯一可行方式）

安全库存、冲次超限、交期超期这类事件**没有业务写入点**，只能扫。项目启动类已有 `@EnableScheduling`，直接加任务类即可，但必须按阿里规约**手动创建线程池**（禁止 `Executors`）：

```java
// config/NotifyScheduleConfig.java
@Bean("notifyTaskScheduler")
public ThreadPoolTaskScheduler notifyTaskScheduler() {
    ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
    scheduler.setPoolSize(2);                                   // 核心线程数固定，避免多任务争抢
    scheduler.setThreadNamePrefix("notify-scan-");              // 线程命名，便于线上定位
    scheduler.setWaitForTasksToCompleteOnShutdown(true);        // 优雅停机
    scheduler.setAwaitTerminationSeconds(30);
    scheduler.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
    return scheduler;
}
```

| 任务 | 频率 | 扫描内容 | 幂等保障 |
|---|---|---|---|
| `NotifyAlertScanTask#scanDailyAlert` | 每日 07:30 | 模具保养/冲次、安全库存、租户到期 | `dedup_key` 带 `yyyyMMdd` |
| `NotifyAlertScanTask#scanOrderAlert` | 每小时 | 工单超期/交期临近、外协超期 | 工单类不带日期（合并刷新） |
| `NotifyArchiveTask#archive` | 每日 03:00 | 已读 90 天归档 | 逻辑删除天然幂等 |

幂等保障是硬要求：唯一索引 `uk_notify_message_dedup` 用 `INSERT ... ON CONFLICT (tenant_id, dedup_key) DO NOTHING/DO UPDATE` 实现，**即使任务重复执行也不会产生重复消息**。

### 5.3 二期演进路径（现在不做，但接口预留）

把 `NotifyService` 的调用点改为发布 `ApplicationEvent`，用 `@TransactionalEventListener(phase = AFTER_COMMIT)` 异步消费——发送方与通知解耦，再加 `t_notify_rule` 配置表实现「不发/发给谁/什么措辞」可配。**注意一期不要提前做**：项目现在零事件机制，贸然引入会与 `FlowLogService` 的同事务先例不一致，且通知与业务强一致的需求本身就不适合异步。

---

## 六、API 契约（与前端 Mock 完全对齐）

### 6.1 接口清单

> `context-path = /api`，下表为 Controller 映射路径，前端实际请求 `/api/notify/**`。

| 方法 | 路径 | 入参 | 返回 | 说明 |
|---|---|---|---|---|
| GET | `/notify/page` | `page`=1、`pageSize`=20、`category`、`status`(空/UNREAD/READ)、`keyword` | `R<PageResult<NotifyMessageVO>>` | 列表分页，`keyword` 匹配标题/内容/单据号 |
| GET | `/notify/unread-count` | — | `R<NotifyUnreadVO>` | 铃铛角标专用，只打 Redis |
| POST | `/notify/{id}/read` | 收件箱ID | `R<Void>` | 单条已读（幂等） |
| POST | `/notify/read-all` | `category`（可选，空=全部） | `R<Integer>` | 返回本次置为已读的条数 |
| POST | `/notify/{id}/handle` | 收件箱ID | `R<Void>` | 待办「去处理」：置已读 + `handle_status=HANDLED` |
| GET | `/notify/detail/{id}` | 收件箱ID | `R<NotifyMessageVO>` | 详情（可选，一期列表已含内容） |

### 6.2 与前端字段的一一对应（保证前端换一行 import 即可）

| 前端 Mock 字段 | VO 字段 | 来源 |
|---|---|---|
| `id` | `id` | `t_notify_inbox.id`（收件箱ID，操作都基于它） |
| `category` | `category` | inbox 冗余列 |
| `level` | `level` | inbox 冗余列 |
| `title` / `content` | 同名 | `t_notify_message` |
| `bizType` / `bizNo` | 同名 | `t_notify_message` |
| `route` | `route` | `t_notify_message`，「去处理」跳转目标 |
| `senderName` | `senderName` | `t_notify_message`，系统消息固定「系统」 |
| `read` | `readFlag` | inbox，前端渲染时映射 |
| `readTime` / `createTime` | 同名 | 全局 Jackson 已统一 `yyyy-MM-dd HH:mm:ss` + GMT+8 |
| — | `handleStatus` | 新增字段，前端可据此把「去处理」换成「已处理」 |

`NotifyUnreadVO`：`{ "total": 108, "byCategory": { "TODO": 8, "ALERT": 35, "BUSINESS": 0, "SYSTEM": 5 } }`

---

## 七、Java 分层与类清单（包结构沿用 `com.jinxu.mes.*`）

| 层 | 类 | 说明 |
|---|---|---|
| entity | `NotifyMessageDO` / `NotifyInboxDO` | 继承 `BaseDO`，自动填充 `tenantId/createdAt/updatedAt/isDeleted` |
| enums | `NotifyCategoryEnum`、`NotifyLevelEnum`、`NotifyBizTypeEnum`、`NotifyHandleStatusEnum` | 均带 `code` + `of(code)`，与 `FlowBizTypeEnum` 风格一致 |
| mapper | `NotifyMessageMapper`、`NotifyInboxMapper` | `extends BaseMapper<T>`，无 XML；`ON CONFLICT` 用 `@Insert` 注解或 `JdbcTemplate` |
| service | `NotifyService`（投递）+ `NotifyQueryService`（查询/已读） | 与 `DefectRecordService` 一致：接口与实现合并为单个 `@Service` 类 |
| controller | `NotifyController` | `@RequiredArgsConstructor`，方法返回 `R<...>` |
| assembler | `NotifyAssembler` | `@Component` 手写 `toVO`，不用 MapStruct |
| config | `NotifyProperties` | `jinxu.mes.notify.*`：全局开关、各阈值、业务动态是否计入角标 |
| task | `NotifyAlertScanTask`、`NotifyArchiveTask` | `@Scheduled` + 自定义 `TaskScheduler` |

写入风格对照 `DefectRecordService`：参数用扁平 `@RequestParam`（查询）与 `dto/NotifySendCmd`（投递），业务异常统一 `throw new BizException(ErrorMsg.XXX)`。

### 7.1 全局开关（对标 `PieceworkProperties`）

```yaml
jinxu:
  mes:
    notify:
      enabled: true            # 总开关，关闭后所有投递静默跳过（不报错）
      business-count-in-badge: false   # 业务动态是否计入铃铛角标
      overdue-ratio: 0.7       # 交期临近时完工进度阈值
      mold-stroke-ratio: 0.95  # 模具冲次预警比例
      defect-rate-threshold: 0.05  # 不良率阈值
      remnant-idle-days: 30    # 余料闲置天数
      keep-read-days: 90       # 已读消息保留天数
```

投递入口第一行判断 `if (!properties.isEnabled()) { return; }` —— 与「报工自动计件」的静默跳过策略保持一致。

---

## 八、权限与租户隔离

| 项 | 规则 |
|---|---|
| 租户隔离 | `tenantId` 由 `MetaObjectHandler` 插入时自动填充（取 `TenantContext`），所有查询强制带 `tenant_id` |
| 数据归属 | 列表/已读/已办接口**一律按 `receiver_id = StpUtil.getLoginIdAsLong()` 过滤**，前端禁止传 `receiverId`（传了也忽略），杜绝越权读他人消息 |
| 接口鉴权 | `AuthInterceptor` 已对 `/**` 做登录 + 租户校验，通知接口无需额外白名单；`X-Client: web` 头校验由 `RateLimitInterceptor` 覆盖 |
| 手动发布公告 | 仅 `roleType = ADMIN` 可调 `POST /notify/publish`，用 `@SaCheckRole` 或服务层显式判断（项目现状是服务层显式判断） |
| 敏感消息 | 「密码修改」「异地登录」只发本人，且正文不回显密码/验证码 |

---

## 九、迁移脚本与上线顺序

1. `backend/src/main/resources/db/migration/V4__notify_center.sql`：建两张表 + 索引（脚本命名沿用 `V{n}__{snake_case}.sql`）；
2. 同步更新总 DDL `/Users/peng/star/jinxumes/sql/jinxumes_v1_schema.sql`（保持主脚本可直接初始化新库）；
3. 后端上线时通知模块默认 `enabled: true`，但**先只接 `SYSTEM` + 定时扫描预警**，观察一天角标数量是否合理（是否刷屏），再逐步接入业务待办——避免上线首日把用户淹没；
4. 前端把 `import { notificationApi } from '@/mock/notification'` 换成 `from '@/api'`（仅两处：`Notification.vue`、`AdminLayout.vue`），并删除 `src/mock/notification.js`；
5. 前端把「离开通知页刷新角标」升级为 60s 轮询 `unread-count`（已确认方案，注意组件卸载时清理定时器）。

---

## 十、分期计划

| 期 | 内容 | 交付价值 |
|---|---|---|
| 一期 | 两表 + 四分类 + 六个接口 + 投递服务 + 定时扫描预警 + 铃铛/列表（前端已完成） | 「该我管的事」自动找人，告别口头通知与翻单据 |
| 二期 | `t_notify_rule` 规则可配、「不发/发谁/措辞」后台可改；SSE 或 WebSocket 实时推送 | 运营可自助调整，无需发版 |
| 三期 | 外部触达通道（企微/钉钉/短信/邮件）+ 发送日志表 + 免打扰时段 | 覆盖不常登录系统的车间管理者 |

---

## 十一、决策记录

### 11.1 已确认（用户拍板，2026-11-17）

| # | 决策点 | 结论 | 连带影响 |
|---|---|---|---|
| 1 | 实时性 | **前端轮询**（60s 打 `unread-count`），一期不引入 SSE | 后端零额外依赖；`AdminLayout` 现在只在进入布局与离开通知页时拉取，需补 60s 定时器 + 组件卸载清理 |
| 2 | 收件人粒度 | **角色 + 责任人**（待办投责任人，预警广播角色） | 投递服务必须有 `sendToRole` 展开逻辑；`t_notify_inbox.receiver_role` 记录命中角色便于排查 |
| 3 | 一期接入范围 | **只接 `SYSTEM` + 定时扫描预警**，业务待办按周逐步接入 | 一期交付物 = 两表 + 六个接口 + 投递服务 + 两个定时任务 + 公告发布入口；`TODO` 调用点分批补 |

### 11.2 按本文建议执行（二期再议）

| # | 决策点 | 结论 | 理由 |
|---|---|---|---|
| 4 | 投递展开模式 | 写时展开 N 行收件箱 | 见 3.2，中小厂收件人基数小，已读状态按人隔离最简单 |
| 5 | 业务动态是否计入角标 | 默认不计入，留 `business-count-in-badge` 开关 | 计入会把角标变成流水计数器，失去信号价值 |
| 6 | 外部触达（企微/钉钉/短信） | 一期不接，留三期 | 需新增依赖与外部应用配置，先验证站内闭环是否够用 |

### 11.3 一期实现顺序建议

1. `V4__notify_center.sql` 建表 → 2. 枚举 / DO / Mapper → 3. `NotifyService` 投递（含去重与 Redis 计数）→ 4. 查询与已读接口 → 5. 定时扫描任务 + `ThreadPoolTaskScheduler` → 6. 公告发布接口（ADMIN）→ 7. 前端切真实接口 + 补轮询 → 8. 逐步补 `TODO` 调用点。
