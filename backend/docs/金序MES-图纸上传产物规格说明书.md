# 金序 MES 图纸上传产物规格说明书

> 版本：v1.0 ｜ 日期：2026-11-20 ｜ 适用范围：产品设计 / 研发实现 / 对接验收
>
> 本说明书定义**五金钣金厂上传客户图纸**后，金序系统应产出的**全部产物**（字段、格式、生成规则、优先级），作为「图纸上传 → 用料预算 → 订单成本测算」这条获客钩子链的产品规格依据。
>
> **输入前提**：部件图纸由**五金厂的客户（下游/终端客户）提供**，五金厂生产/计划人员**只负责上传**，金序不提供绘图能力，只做"上传即算"。
>
> **配套文档**：
> - 《金序MES-功能缺口分析与垂直赛道补缺规划表.md》（板材套料/报价核价等补缺项来源）
> - 《金序MES-付费档位功能规划表.md》（产物所属档位：基础版/增强版）

---

## 一、总览

上传一张图纸，金序**一次上传、多产物输出**，覆盖"算料 → 算本 → 报价 → 生产 → 沉淀"五层：

| 层 | 产物类 | 回答的问题 | 生成方式 | 价值定位 |
|---|---|---|---|---|
| **A** | 图纸解析产物 | 系统读懂了什么？ | 上传即解析 | 源数据 |
| **B** | 用料预算产物 | 要几张板、利用率多少、材料花多少钱？ | 上传即算 | **钩子①「省材料」** |
| **C** | 成本测算与报价产物 | 这单全链路成本多少、报多少能赚？ | 需成本参数 | **钩子②「算盈亏」** |
| **D** | 生产执行产物 | 怎么开工、领什么料？ | 需工艺模板 | 转化接点 |
| **E** | 沉淀资产产物 | 历史零件/板材/报价怎么复用？ | 长期积累 | 护城河 |

**产物流转链**：

```
上传图纸
  → A 零件解析（读对图纸）
  → B 用料预算（板材张数/利用率/材料成本/2D图）      ← 钩子①
  → C 成本测算 + 报价单（全链路成本/建议报价）        ← 钩子②
  → D 生成工单/领料单/工艺卡（接 MES 执行）
  → E 实报工 → OrderCost 实际核算 → 与 C 测算对比（差异分析）
```

---

## 二、A. 图纸解析产物

**生成时机**：图纸上传后即时解析。**定位**：源数据，供用户核对"系统是否读对"。

### A.1 产物结构

| 字段 | 类型 | 说明 |
|---|---|---|
| `drawingId` | Long | 图纸唯一标识 |
| `orderId` / `partId` | Long | 关联订单 / 零件（可为空，上传后可人工挂靠） |
| `fileName` | String | 原文件名 |
| `fileFormat` | Enum | `DXF` / `DWG` / `PDF_VECTOR` / `IMAGE` |
| `parseStatus` | Enum | `PARSED` 已解析 / `NEED_CONFIRM` 需人工确认 / `FAILED` 无法解析 |
| `version` | Int | 图纸版本号（客户改图递增） |
| `previewUrl` | String | 原图缩略预览（对象存储 URL） |
| `parts[]` | Array | 解析出的零件列表（见 A.2） |
| `warnings[]` | String[] | 解析告警（如"未识别板厚""存在无法解析的样条曲线"） |

### A.2 `parts[]`（单个零件）

| 字段 | 类型 | 说明 |
|---|---|---|
| `partNo` | String | 图号 |
| `partName` | String | 零件名称 |
| `qty` | Int | 数量 |
| `material` | String | 材质（图纸可识别时） |
| `thickness` | Decimal | 板厚（图纸可识别时；不可识别需人工补） |
| `outerSize` | {w,h} | 外包尺寸 |
| `area` | Decimal | 轮廓面积（用于算料） |
| `polygon` | [[x,y]...] | 外轮廓多边形点（异形件） |
| `holes[]` | [[[x,y]...]...] | 孔/内轮廓多边形 |
| `featureCount` | {holes,slots,bends} | 孔/槽/折弯线数量（便于工艺参考） |

### A.3 解析规则

- **DXF**：ezdxf 直接解析几何、面积、轮廓。
- **DWG**：经 **ODA File Converter** 转 DXF 后解析。
- **PDF（矢量）**：尝试提取矢量轮廓；不精确时置 `NEED_CONFIRM`。
- **图片/扫描件**：置 `FAILED`，提示"请补 DXF 或手工录入尺寸/矩形"。

---

## 三、B. 用料预算产物（算料单）

**生成时机**：解析成功后即时排样计算。**定位**：钩子①核心产物，零门槛立即可见价值。

### B.1 产物结构

| 字段 | 类型 | 说明 |
|---|---|---|
| `budgetId` | Long | 算料单标识 |
| `drawingId` / `orderId` | Long | 来源图纸 / 订单 |
| `sheetSpec` | Object | 板材规格：`material`、`thickness`、`width`、`height`、`unitPrice`（板材库有价时自动带） |
| `sheets[]` | Array | 每张板材的排样（见 B.2） |
| `summary` | Object | 汇总（见 B.3） |
| `remnant[]` | Array | 余料清单（见 B.4） |
| `svgContent` / `svgUrl` | String | 2D 评估图（SVG 矢量，可打印/导出 PDF） |
| `algorithm` | Enum | `RECT` 矩形件排样 / `IRREGULAR` 异形件排样 |
| `generatedAt` | DateTime | 生成时间 |

### B.2 `sheets[]`（单张板材）

| 字段 | 类型 | 说明 |
|---|---|---|
| `sheetIndex` | Int | 第几张板 |
| `utilization` | Decimal | 该板利用率 % |
| `placements[]` | Array | 零件布局：`{partNo, x, y, rotation}` |

### B.3 `summary`（汇总）

| 字段 | 说明 |
|---|---|
| `totalSheets` | 板材总张数（按规格） |
| `avgUtilization` | 平均利用率 % |
| `totalSheetArea` | 板材总面积 |
| `totalPartArea` | 零件总面积 |
| `materialWeight` | 材料总重量（面积×密度×板厚） |
| `materialCost` | 材料成本 = 用量 × 板材单价 |
| `sheetDemand[]` | 板材需求清单：`{规格, 张数}` |

### B.4 `remnant[]`（余料）

| 字段 | 说明 |
|---|---|
| `size` | `{width, height}` 余料尺寸 |
| `qty` | 数量 |
| `material` / `thickness` | 材质 / 板厚 |
| → | **自动进入余料库（Remnant），供下次套料优先调用** |

### B.5 导出物

- **2D 评估图纸**：SVG/PDF，标注板材边界、零件编号、旋转、利用率、余料区。
- **算料单**：Excel/PDF（板材需求、利用率、材料成本、余料）。

---

## 四、C. 成本测算与报价产物

**生成时机**：B 完成后，结合**成本参数库**计算。**定位**：钩子②"算盈亏"，需参数（有行业默认模板）。

### C.1 成本测算结构

| 成本项 | 字段 | 计算 |
|---|---|---|
| 材料成本 | `materialCost` | 来自 B（用量×单价） |
| 工时成本 | `laborCost[]` | 各工序：`{process, hours, rate, amount}` |
| 表面处理 | `surfaceCost[]` | `{type(喷涂/电镀/氧化), area, unitPrice, amount}` |
| 模具摊销 | `moldAmortization` | `{moldCost, amortizeQty, amount}` |
| 外协成本 | `outsourcingCost[]` | `{part, unitPrice, qty}` |
| 设备/能耗 | `equipmentCost`（可选） | 按 OEE/机时分摊 |
| 质量成本 | `qualityCost`（可选） | 不良/返工率 |
| 管理/财务费用 | `overheadCost` | 费率 × 小计 |
| 利润 | `profit` | 目标毛利率 × 成本 |
| **合计** | `unitCost` / `totalCost` | 单件成本 / 整单成本 |

**报价建议**：`suggestedPrice = totalCost × (1 + profitRate)`。

### C.2 报价单结构（对客户）

| 字段 | 说明 |
|---|---|
| `quoteNo` | 报价单号 |
| `customer` | 客户 |
| `partList[]` | 零件清单与单价：`{partNo, qty, unitPrice, amount}` |
| `totalPrice` | 报价总额 |
| `validUntil` | 有效期 |
| `terms` | 付款/交期条款 |

### C.3 依赖

- **成本参数库**：工费率、表面处理单价、模具摊销规则、外协单价、管理费率、目标毛利率。
- **行业默认模板**：五金钣金常见费率预置，客户校准后更准。
- **诚实标注"估算值"**：给建议价/区间，不做精确会计承诺。

---

## 五、D. 生产执行产物

**生成时机**：B/C 确认后，按工艺模板生成。**定位**：从钩子到 MES 的转化接点——"算完料就能开工"。

### D.1 工单 / 生产任务

| 字段 | 说明 |
|---|---|
| `orderId` / `partNo` | 关联订单 / 零件 |
| `routing[]` | 工艺路线：`{opSeq, process(下料/折弯/焊接/打磨/喷涂), stdHours, workCenter, qty}` |
| `sourceBudgetId` | 来源算料单（可追溯） |

> 生成的工序任务直接进入 MES 的**派工/领取池**（复用 OrderTask）。

### D.2 领料单（BOM）

| 字段 | 说明 |
|---|---|
| `sheetItems[]` | 板材领料：`{规格, 张数}`（来自 B） |
| `remnantItems[]` | **余料优先调用**：先扣余料库，再领新板 |

### D.3 工艺卡 / 工序清单

- 每道工序的工艺要求、标准工时、设备/工作中心，可打印下发。

---

## 六、E. 沉淀资产产物

**生成时机**：随业务长期积累。**定位**：护城河——越用越离不开。

| 资产 | 结构要点 | 价值 |
|---|---|---|
| **零件库** | `{partNo, geometry, material, thickness, customer, historyPrice}` | 复用零件几何，避免重复解析 |
| **板材库** | `{material, thickness, width, height, unitPrice, stock}` | 算成本、算库存的基础 |
| **成本参数库** | `{laborRates, surfacePrices, moldRule, overheadRate, profitRate}` | 测算准确度的根基，客户粘性来源 |
| **图纸版本记录** | `{drawingId, version, fileUrl, parsedAt, basedBudgetId}` | 客户改图可追溯、可重算 |
| **报价 vs 实际成本** | `{quoteId, estimatedCost, actualCost, variance}` | 接 OrderCost 后事后核算，差异分析闭环 |

---

## 七、接口契约（建议）

| 接口 | 方法 | 用途 |
|---|---|---|
| `/drawing/upload` | POST | 上传图纸（multipart 或 OSS 预签名 URL），批量 |
| `/nesting/assess` | POST | 提交用料预算任务（同步小件 / 异步大件），返回 `budgetId` 或 `taskId` |
| `/nesting/result/{taskId}` | GET | 异步轮询算料结果 |
| `/cost/estimate` | POST | 基于预算 + 成本参数生成成本测算 |
| `/quotation/generate` | POST | 生成报价单 |
| `/production/task/generate` | POST | 由预算/成本生成工单、领料单 |

**调用关系**：Java 金序业务服务 → **Python 套料微服务/云函数**（`NestingProvider` 适配，返回 B 产物）；C/D 在 Java 侧基于 B + 参数库计算。

---

## 八、产物优先级与版本演进（MVP）

| 阶段 | 产物集 | 说明 |
|---|---|---|
| **P0（钩子立起来）** | A 零件解析 + B 板材张数/利用率/材料成本/2D 评估图 | **上传即出**，零门槛获客 |
| **P1（升级钩子）** | 余料清单 + C 成本测算 + 报价单 | 需成本参数库 + 行业模板 |
| **P2（接 MES）** | D 工单/领料单/工艺卡 + 派工 | 需工艺模板 |
| **P3（闭环沉淀）** | E 零件库/板材库/参数库 + 报价 vs 实际差异分析 | 接 OrderCost 事后核算 |

---

## 九、非功能要求

1. **数据安全**：图纸是客户核心资产 → **租户隔离 + 加密存储 + 可删除**；未授权不得外泄。
2. **格式兼容**：DXF 优先、DWG 经 ODA 转换、PDF/图片兜底人工录入（决定钩子覆盖率）。
3. **精度声明**：B/C 为**估算级**，标注区间与余量，不做精确生产承诺；一次算错=口碑崩塌，精度是生命线。
4. **版本管理**：客户改图频繁，算料必须绑定"基于哪版图纸"，改图后可重算并留痕。
5. **大文件**：DXF 走 OSS，不塞请求体；大件量走**异步任务 + 队列**。
6. **降级**：套料服务不可用时，退化为"手工录入利用率/张数"，不阻塞主业务。

---

## 十、一句话总结

**上传一张图纸，金序输出五类产物：A 零件解析（读懂图纸）→ B 用料预算（几张板/利用率/材料成本/2D 图，钩子①）→ C 成本测算与报价（全链路成本/建议价，钩子②）→ D 生产工单与领料（接 MES 执行）→ E 零件/板材/参数/版本沉淀（护城河）。其中 A+B 为"上传即出"的最小钩子，C 为升级钩子，D 为转化接点，E 为长期粘性。**
