# 金序 MES 能力插件（Agent）架构设计文档

> 版本：v1.0 ｜ 日期：2026-11-20 ｜ 适用范围：架构设计 / 研发实现 / 评审验收
>
> 本文档定义金序 MES 中**特殊能力（图纸解析、用料预算、成本测算、报价、工单生成等）**如何以**标准化 Agent 接口 + 可插拔插件**的形式接入与编排，作为「图纸上传 → 用料预算 → 订单成本测算」能力链的技术底座。
>
> **配套文档**：
> - 《金序MES-图纸上传产物规格说明书.md》（各 Agent 的产物 A~E 字段定义）
> - 《金序MES-功能缺口分析与垂直赛道补缺规划表.md》（能力来源）
> - 《金序MES-付费档位功能规划表.md》（Agent 的按档灰度/售卖依据）

---

## 一、背景与定位

### 1.1 问题

「图纸解析、用料预算、成本测算、报价、工单生成」等是**特殊能力**，其实现形态各异（Java 本地、Python 微服务、云函数、未来 LLM），且随业务演进会不断替换/新增。若业务代码直接依赖具体实现，将导致：**实现一换就得改业务、能力无法按档灰度、故障无法独立隔离**。

### 1.2 定位：Agent = 能力插件，不是 AI 智能体

| 概念 | 含义 | 金序场景 |
|---|---|---|
| AI Agent（LLM 智能体） | 大模型 + 工具编排、自主决策 | 仅少数能力需要（智能核价/异常诊断），**可选、后置** |
| **能力插件 Agent（本方案）** | 标准化、可插拔的**能力执行单元** | 解析/算料/测算/报价/工单——**绝大多数是确定性计算** |

**核心立场**：**不把所有能力硬套成 LLM Agent。** 用一套「能力插件 SPI」，让确定性服务（Java/Python/云函数）与可选 LLM Agent **按同一契约接入**——既达成"标准化接口、可拔插插件"，又不被 AI 概念绑架。

---

## 二、设计目标与原则

| 目标 | 说明 |
|---|---|
| **接口标准化** | 一套 `MesAgent` 接口 + 能力码 + 版本化 JSON 契约，所有能力统一入口 |
| **可插拔** | 本地/微服务/云函数/LLM 可按配置增删替换，业务代码零改动 |
| **声明式编排** | A→B→C→D 用 Pipeline 串接，而非硬编码调用 |
| **统一治理** | 同步/异步、超时、重试、熔断、降级、幂等、多租户、可观测集中封装 |
| **按档云化** | 复用已有 `@FeatureEnabled`/`industryPackage`，Agent 可按档灰度与售卖 |

**设计原则**：
1. 接口先行、实现可换；
2. 确定性能力用能力插件、不套 LLM；
3. 复用已有能力开关体系，不另造轮子；
4. 轻量编排起步，避免过早引入重型工作流引擎；
5. 渐进落地，先 2~3 个 Agent 跑通再扩展。

---

## 三、总体架构（四层）

```
┌──────────────────────────────────────────────┐
│ 业务层：Order / Part / Drawing 业务用例          │
│   只依赖 AgentGateway / 能力码，不依赖任何实现      │
├──────────────────────────────────────────────┤
│ 编排层：AgentOrchestrator + AgentPipeline        │
│   AgentRegistry（注册中心）                       │
│   AgentInvoker（同步/异步调度 + 治理）             │
├──────────────────────────────────────────────┤
│ 适配层：Agent SPI + 适配器                        │
│   LocalAgent｜HttpAgent｜CloudAgent｜LlmAgent｜Mock│
├──────────────────────────────────────────────┤
│ 实现层：具体 Agent（jar 插件 / 微服务 / 云函数）     │
└──────────────────────────────────────────────┘
        │
        ├─ 存储：t_agent_registry / t_agent_invocation_log
        └─ 开关：@FeatureEnabled + t_package_feature / t_tenant_feature
```

**依赖方向**：业务层 →（仅依赖）网关/接口 → 适配层 → 实现层。**实现层对业务层不可见**，这是可插拔的本质。

---

## 四、标准接口契约

### 4.1 能力码（Capability Code，稳定契约）

```java
public final class AgentCapabilities {
    public static final String DRAWING_PARSE      = "drawing.parse";             // A 图纸解析
    public static final String MATERIAL_BUDGET    = "material.budget";           // B 用料预算
    public static final String COST_ESTIMATE      = "cost.estimate";             // C 成本测算
    public static final String QUOTATION_GENERATE = "quotation.generate";        // C 报价单
    public static final String PRODUCTION_TASK    = "production.task.generate";  // D 工单/领料
}
```

### 4.2 Agent 接口

```java
public interface MesAgent<I extends AgentRequest, O extends AgentResponse> {
    /** 能力码（唯一） */
    String capability();
    /** 契约版本（语义化，如 1.0） */
    String version();
    /** 元数据：同步/异步、超时、所需参数、依赖能力 */
    AgentMeta meta();
    /** 执行 */
    O execute(I input, AgentContext ctx);
    /** 可用性/健康探测 */
    default boolean available() { return true; }
}

public class AgentMeta {
    boolean async;          // 是否异步执行
    long    timeoutMs;      // 超时
    String  payloadSchema;  // JSON Schema 版本标识
    Set<String> dependsOn;  // 依赖的上游能力码
}
```

### 4.3 请求 / 响应信封

```java
public class AgentRequest {
    String  capability;
    String  version;
    Long    tenantId;         // 多租户隔离，必带
    Long    userId;
    String  traceId;          // 全链路追踪
    String  idempotencyKey;   // 幂等
    JsonNode payload;         // 版本化业务数据（JSON Schema 约束）
}

public class AgentResponse {
    AgentStatus status;       // SUCCESS / NEED_CONFIRM / FAIL
    JsonNode    payload;      // 业务产物（对齐《产物规格说明书》A~D）
    List<Artifact> artifacts; // 2D评估图、算料单等文件（OSS 引用）
    List<String> warnings;
    AgentCostMeta cost;       // 耗时/资源/费用，供监控与计费
}
```

### 4.4 上下文

```java
public class AgentContext {
    Long   tenantId;
    Long   userId;
    String traceId;
    Set<String> enabledFeatures;  // 当前租户/档位已启用能力（来自 FeatureToggle）
    Map<String, Object> params;   // 成本参数、工艺模板等
}
```

**契约版本化**：payload 用 JSON Schema 标注版本；新增字段一律 optional，破坏性变更升 major。

---

## 五、可插拔机制

### 5.1 三种接入方式，统一 SPI

| 接入形态 | 适配器 | 注册方式 |
|---|---|---|
| Java 本地实现 | `LocalAgentAdapter` | `@AgentComponent` 自动扫描注册 |
| Python 微服务/云函数 | `HttpAgentAdapter` | 配置驱动（endpoint/协议/鉴权/超时） |
| LLM / 第三方 API | `LlmAgentAdapter` | 配置驱动 |
| 测试 / 降级 | `MockAgentAdapter` | 配置启用 |

### 5.2 注册中心

```java
@Component
public class AgentRegistry {
    private final Map<String, List<MesAgent<?,?>>> map = new ConcurrentHashMap<>();

    public void register(MesAgent<?,?> agent) {
        map.computeIfAbsent(agent.capability(), k -> new CopyOnWriteArrayList<>()).add(agent);
    }

    /** 同能力多实现：按 版本兼容 + 优先级 + 可用性 选择 */
    public MesAgent<?,?> resolve(String capability, String wantVersion, AgentContext ctx) {
        // 过滤：enabled feature、available、版本兼容；按 priority 降序取首个
        ...
    }
}
```

### 5.3 能力开关（复用已有机制）

Agent 绑定 `feature_code`，纳入现有 `@FeatureEnabled` + `t_package_feature`（行业包默认）/`t_tenant_feature`（租户显式）体系：
- **按档灰度**：基础版/增强版启用不同 Agent；
- **租户级开关**：同档位内单独关闭某能力；
- **降级兜底**：能力关闭时业务走降级路径（如套料→手工估料）。

### 5.4 配置示例（外部 Agent）

```yaml
mes:
  agents:
    - capability: material.budget
      provider: http
      version: "1.0"
      endpoint: http://nesting-service:8000/nesting/assess
      timeout-ms: 120000
      auth: signature
      feature-code: FEAT_NESTING
      priority: 100
```

---

## 六、编排层：声明式 Pipeline

### 6.1 流水线（A→B→C→D）

```java
AgentPipeline pipeline = AgentPipeline.newPipeline()
    .step(AgentCapabilities.DRAWING_PARSE)        // A
    .step(AgentCapabilities.MATERIAL_BUDGET)      // B（依赖 A）
    .step(AgentCapabilities.COST_ESTIMATE)        // C（依赖 B + 成本参数）
    .step(AgentCapabilities.QUOTATION_GENERATE)   // C 对外产物
    .step(AgentCapabilities.PRODUCTION_TASK);     // D
```

### 6.2 编排器职责

| 职责 | 说明 |
|---|---|
| **依赖传递** | 上一步 `AgentResponse.payload` 作为下一步入参（映射到该 Agent 的 schema） |
| **同步/异步混合** | 大件套料走异步 task + 轮询/回调，编排器统一 await |
| **Saga 补偿** | 某步失败不回滚已成功步骤（如成本失败保留用料预算） |
| **并行** | 无依赖步骤并行（如多零件并行解析） |
| **可中断/可重试** | 每步可重试（幂等保证），失败可降级 |

---

## 七、执行模式：统一 Invoker

```java
public class AgentInvoker {
    // 同步（小件量、秒级）
    public <I,O> O invoke(String cap, I req, AgentContext ctx);
    // 异步（大件/长任务，返回 taskId，可轮询/回调）
    public String submit(String cap, I req, AgentContext ctx);
}
```

对业务层**透明**：Invoker 统一封装 **超时、重试、熔断、降级、可观测**。

---

## 八、治理

| 维度 | 设计 |
|---|---|
| **多租户隔离** | `AgentContext.tenantId` 必带；产物按租户隔离存储，禁止跨租户 |
| **可观测** | 每次调用写 `t_agent_invocation_log`（trace、耗时、状态、成本、失败率）——Agent 为独立监控/告警单元 |
| **限流/熔断/降级** | 按 Agent 维度熔断；不可用时降级到 Mock/手工（不影响其他能力） |
| **幂等** | `idempotencyKey` 防重复上传/重复算料 |
| **契约版本** | `version` + JSON Schema；兼容策略见 4.4 |
| **计费核算** | `AgentCostMeta` 记录资源消耗，支撑按档/云函数成本核算 |

---

## 九、数据模型

### 9.1 注册表 `t_agent_registry`

```sql
CREATE TABLE t_agent_registry (
  id           BIGSERIAL PRIMARY KEY,
  tenant_id    BIGINT       NOT NULL,          -- 租户隔离
  capability   VARCHAR(64)  NOT NULL,          -- 能力码，如 material.budget
  provider     VARCHAR(64)  NOT NULL,          -- local/http/cloud/llm
  version      VARCHAR(16)  NOT NULL,          -- 契约版本
  endpoint     VARCHAR(255),                   -- http/cloud 地址
  protocol     VARCHAR(16),                    -- http/grpc/file
  auth_type    VARCHAR(16),                    -- none/signature/bearer
  config_json  JSONB,                          -- 超时/重试/参数
  feature_code VARCHAR(64),                    -- 绑定功能开关
  status       SMALLINT     DEFAULT 1,         -- 1启用/0停用
  priority     INT          DEFAULT 0,         -- 同能力多实现优先级
  create_time  TIMESTAMP,
  update_time  TIMESTAMP,
  deleted      SMALLINT     DEFAULT 0,
  CONSTRAINT uk_agent UNIQUE (tenant_id, capability, provider, version)
);
```

### 9.2 调用日志 `t_agent_invocation_log`

```sql
CREATE TABLE t_agent_invocation_log (
  id           BIGSERIAL PRIMARY KEY,
  tenant_id    BIGINT       NOT NULL,
  trace_id     VARCHAR(64),
  capability   VARCHAR(64),
  provider     VARCHAR(64),
  version      VARCHAR(16),
  request_hash VARCHAR(64),                    -- 幂等键
  status       VARCHAR(16),                    -- SUCCESS/NEED_CONFIRM/FAIL
  cost_ms      BIGINT,
  cost_meta    JSONB,
  created_at   TIMESTAMP DEFAULT now()
);
CREATE INDEX idx_agent_log_trace ON t_agent_invocation_log (trace_id);
CREATE INDEX idx_agent_log_cap   ON t_agent_invocation_log (tenant_id, capability, created_at);
```

---

## 十、Python 套料 Agent 接入示例

### 10.1 契约映射（`material.budget`）

- **Agent 接口入参**（`AgentRequest.payload`）：
```json
{
  "sheet": { "width": 2440, "height": 1220, "thickness": 2, "material": "Q235" },
  "parts": [ { "partNo": "P1", "qty": 10, "geometry": "<DXF/OSS引用或polygon>" } ],
  "options": { "spacing": 5, "margin": 10, "allowRotate": true }
}
```
- **返回**（`AgentResponse.payload`）：对齐《产物规格说明书》B（`sheets/summary/remnant`）+ `svgUrl`。

### 10.2 适配方式

- Python 服务用 FastAPI 暴露 `/nesting/assess`；
- 金序侧 `HttpAgentAdapter` 按 `t_agent_registry` 的 `endpoint/auth/timeout` 注册；
- 大件量走异步：Python 返回 `taskId`，`AgentInvoker` 轮询 `/nesting/result/{taskId}`。

### 10.3 治理要点

- 冷启动 → 预留实例/预置并发；
- 大文件 → DXF 走 OSS，不塞请求体；
- 降级 → 服务不可用回退"手工估料"，不阻塞主业务。

---

## 十一、能力 ↔ 产物映射

| 能力码 | 产物层 | 同步/异步 | 依赖 |
|---|---|---|---|
| `drawing.parse` | A 图纸解析 | 同步 | — |
| `material.budget` | B 用料预算 | 小同步/大异步 | A |
| `cost.estimate` | C 成本测算 | 同步 | B + 成本参数库 |
| `quotation.generate` | C 报价单 | 同步 | cost.estimate |
| `production.task.generate` | D 工单/领料 | 同步 | B/C + 工艺模板 |

> E 沉淀资产由各 Agent 产物落库累积，不单独作为 Agent。

---

## 十二、落地清单与分阶段

| 阶段 | 内容 |
|---|---|
| **P0** | `MesAgent` SPI + `AgentRegistry` + `AgentInvoker`；封装 `drawing.parse`（Java 本地）与 `material.budget`（Python HTTP）两个 Agent，跑通 A→B Pipeline |
| **P1** | 加 `cost.estimate` / `quotation.generate`，接成本参数库；异步套料 task 接入 Invoker |
| **P2** | 加 `production.task.generate`（工单/领料）；Agent 绑定 `feature_code`，按档灰度 |
| **P3** | 可选 LLM Agent（智能核价/异常诊断）走同一 SPI；`t_agent_invocation_log` 可观测/计费上线 |

---

## 十三、风险与权衡

1. **不套 LLM**：确定性计算（套料/解析/测算）用标准服务接口，避免不确定性成本。
2. **避免过度编排**：MVP 用轻量 `AgentOrchestrator` + 固定 Pipeline，暂不引入重型工作流引擎。
3. **契约稳定性**：能力码是长期契约，谨慎命名；payload schema 严格版本化。
4. **外部 Agent 依赖**：Python/云函数不可用时必须降级，不能让能力故障拖垮主业务。
5. **多实现共存**：同能力多 provider 用 `priority` 选择，需明确优先级与回退顺序。
6. **契约与产物一致性**：Agent response schema 必须与《产物规格说明书》同步维护，防止漂移。

---

## 十四、总结

**将图纸解析、用料预算、成本测算、报价、工单生成等特殊能力统一抽象为「能力插件 Agent」：以一套 `MesAgent` 标准接口 + 能力码 + 版本化 JSON 契约接入，通过注册中心按「本地/HTTP/云函数/LLM」可插拔，用编排器串成 A→B→C→D 声明式 Pipeline，统一封装同步/异步、超时、熔断、降级、幂等、多租户与可观测，并复用 `@FeatureEnabled` 做按档灰度——确定性计算不套 LLM，LLM 能力按同一接口后置接入。**
