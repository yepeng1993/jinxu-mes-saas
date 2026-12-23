package com.jinxu.mes.task;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.jinxu.mes.config.NotifyProperties;
import com.jinxu.mes.dto.NotifySendCmd;
import com.jinxu.mes.entity.MaterialDO;
import com.jinxu.mes.entity.MoldDO;
import com.jinxu.mes.entity.MoldMaintenanceDO;
import com.jinxu.mes.entity.OutsourcingIssueDO;
import com.jinxu.mes.entity.OutsourcingReturnDO;
import com.jinxu.mes.entity.ProductionOrderDO;
import com.jinxu.mes.entity.RemnantDO;
import com.jinxu.mes.entity.StockDO;
import com.jinxu.mes.entity.TenantDO;
import com.jinxu.mes.enums.NotifyBizTypeEnum;
import com.jinxu.mes.enums.NotifyCategoryEnum;
import com.jinxu.mes.enums.NotifyHandleStatusEnum;
import com.jinxu.mes.enums.NotifyLevelEnum;
import com.jinxu.mes.mapper.MaterialMapper;
import com.jinxu.mes.mapper.MoldMaintenanceMapper;
import com.jinxu.mes.mapper.MoldMapper;
import com.jinxu.mes.mapper.OutsourcingIssueMapper;
import com.jinxu.mes.mapper.OutsourcingReturnMapper;
import com.jinxu.mes.mapper.ProductionOrderMapper;
import com.jinxu.mes.mapper.RemnantMapper;
import com.jinxu.mes.mapper.StockMapper;
import com.jinxu.mes.mapper.TenantMapper;
import com.jinxu.mes.service.NotifyService;
import com.jinxu.mes.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * 站内消息 · 预警类定时扫描任务。
 *
 * <p>按设计文档 2.4「预警类投递矩阵」实现 7 类预警扫描，每类一个私有方法，由两个 {@code @Scheduled}
 * 入口按频率分组调度（见 5.2）：每日 07:30 跑「安全库存 / 模具冲次 / 模具保养 / 不良率 / 余料待处置」，
 * 每小时跑「工单超期 / 交期临近 / 外协超期」。其中「余料待处置」为设计文档 2.4 的待办类事件
 * （时间条件触发），与业务 Service 内投递的其余待办互补。</p>
 *
 * <p><b>租户上下文</b>：定时任务无请求上下文，故遍历 {@code t_tenant} 中正常租户，
 * 逐租户显式设置 {@link TenantContext} 后再调用 {@link NotifyService}（投递服务内部从
 * TenantContext 取 tenantId）。扫描结束务必 {@code clear()}，避免线程复用导致串租户。</p>
 *
 * <p><b>隔离与幂等</b>：每类扫描每租户独立 try/catch，单类/单租户失败不影响其余；去重键按
 * 设计文档 2.5——每日类事件带 {@code yyyyMMdd}（DO NOTHING），超期类事件不带日期
 * （mergeOnConflict 合并刷新，防刷屏）。所有投递一律走 {@link NotifyService}，
 * 由它统一处理去重、未读计数与总开关。</p>
 *
 * <p><b>部署假设</b>：项目为单实例部署，不存在多实例并发重复执行；若改多实例，需引入分布式锁
 * 或调度中心（与 {@link NotifyArchiveTask} 的说明一致）。</p>
 *
 * @author jinxu
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotifyAlertScanTask {

    /** 角色编码：工程师 */
    private static final String ROLE_ENGINEER = "ENGINEER";

    /** 角色编码：仓库 */
    private static final String ROLE_WAREHOUSE = "WAREHOUSE";

    /** 角色编码：管理员 */
    private static final String ROLE_ADMIN = "ADMIN";

    /** 工单状态：完工 */
    private static final int ORDER_STATUS_FINISHED = 5;

    /** 工单状态：已入库 */
    private static final int ORDER_STATUS_STOCKED = 6;

    /** 工单状态：作废 */
    private static final int ORDER_STATUS_CANCELLED = 7;

    /** 模具状态：停用 */
    private static final int MOLD_STATUS_STOPPED = 3;

    /** 模具状态：报废 */
    private static final int MOLD_STATUS_SCRAPPED = 4;

    /** 模具保养计划状态：待办 */
    private static final int MOLD_MAINT_STATUS_PENDING = 1;

    /** 外协单据有效状态（发料单=已发料 / 回料单=已回料） */
    private static final int OUTSOURCING_STATUS_ACTIVE = 2;

    /** 余料状态：可用（待处置扫描仅针对仍可用的余料） */
    private static final int REMNANT_STATUS_AVAILABLE = 1;

    /** 外协约定回料周期（天）：发料后超过该天数且未回料即视为超期（表内无「约定回料日期」字段，取默认周期兜底） */
    private static final long OUTSOURCING_RETURN_OVERDUE_DAYS = 15;

    /** 不良率扫描回看天数，避免全表扫描历史工单 */
    private static final long DEFECT_RATE_LOOKBACK_DAYS = 90;

    /** 路由：生产工单 */
    private static final String ROUTE_ORDER = "/production/order";

    /** 路由：库存 */
    private static final String ROUTE_STOCK = "/inventory/stock";

    /** 路由：模具 */
    private static final String ROUTE_MOLD = "/mold/list";

    /** 路由：外协发料单（预警对象是「未回料的发料单」，跳回料单列表反而查不到任何数据） */
    private static final String ROUTE_OUTSOURCING_ISSUE = "/outsourcing/issue";

    /** 路由：质不良 */
    private static final String ROUTE_DEFECT = "/quality/defect";

    /** 路由：余料台账 */
    private static final String ROUTE_REMNANT = "/inventory/remnant";

    /** 去重键前缀：工单已超期（不带日期，合并刷新） */
    private static final String DEDUP_ORDER_OVERDUE = "ALERT:ORDER_OVERDUE:";

    /** 去重键前缀：工单交期临近（不带日期，合并刷新） */
    private static final String DEDUP_ORDER_DUE_SOON = "ALERT:ORDER_DUE_SOON:";

    /** 去重键前缀：库存低于安全库存（带日期，按天去重） */
    private static final String DEDUP_STOCK_LOW = "ALERT:STOCK_LOW:";

    /** 去重键前缀：模具冲次接近上限（带日期，按天去重） */
    private static final String DEDUP_MOLD_STROKE = "ALERT:MOLD_STROKE:";

    /** 去重键前缀：模具保养到期（带日期，按天去重） */
    private static final String DEDUP_MOLD_MAINT = "ALERT:MOLD_MAINT:";

    /** 去重键前缀：外协超期未回料（不带日期，合并刷新） */
    private static final String DEDUP_OUTSOURCING_OVERDUE = "ALERT:OUTSOURCING_OVERDUE:";

    /** 去重键前缀：不良率超阈值（带日期，按天去重） */
    private static final String DEDUP_DEFECT_RATE = "ALERT:DEFECT_RATE:";

    /** 去重键前缀：余料待处置（待办类，不带日期，办结前一直挂） */
    private static final String DEDUP_REMNANT_IDLE = "TODO:REMNANT_IDLE:";

    /** 去重键时间粒度：年月日 */
    private static final DateTimeFormatter DATE_TAG = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final NotifyService notifyService;
    private final NotifyProperties notifyProperties;
    private final TenantMapper tenantMapper;
    private final ProductionOrderMapper productionOrderMapper;
    private final StockMapper stockMapper;
    private final MaterialMapper materialMapper;
    private final MoldMapper moldMapper;
    private final MoldMaintenanceMapper moldMaintenanceMapper;
    private final OutsourcingIssueMapper outsourcingIssueMapper;
    private final OutsourcingReturnMapper outsourcingReturnMapper;
    private final RemnantMapper remnantMapper;

    // ==================== 调度入口 ====================

    /**
     * 每日类预警扫描（每日 07:30）：安全库存、模具冲次、模具保养、不良率、余料待处置。
     */
    @Scheduled(cron = "0 30 7 * * ?", scheduler = "notifyTaskScheduler")
    public void scanDailyAlert() {
        scanStockLow();
        scanMoldStroke();
        scanMoldMaintenance();
        scanDefectRate();
        scanRemnantIdle();
    }

    /**
     * 超期类预警扫描（每小时）：工单超期、工单交期临近、外协超期未回料。
     */
    @Scheduled(cron = "0 0 * * * ?", scheduler = "notifyTaskScheduler")
    public void scanOrderAlert() {
        scanOrderOverdue();
        scanOrderDueSoon();
        scanOutsourcingOverdue();
    }

    // ==================== 各类扫描 ====================

    /**
     * 工单已超期：计划完工时间早于当前且未完工 → 工单责任人 + 角色 ENGINEER，P0。
     */
    private void scanOrderOverdue() {
        runPerTenant("工单已超期", tenantId -> {
            LocalDate today = LocalDate.now();
            List<ProductionOrderDO> orders = productionOrderMapper.selectList(new QueryWrapper<ProductionOrderDO>()
                    .eq("tenant_id", tenantId)
                    .isNotNull("plan_end_date")
                    .lt("plan_end_date", today)
                    .notIn("status", ORDER_STATUS_FINISHED, ORDER_STATUS_STOCKED, ORDER_STATUS_CANCELLED)
                    .select("id", "order_no", "plan_end_date", "created_by"));
            int sent = 0;
            for (ProductionOrderDO order : orders) {
                long overdueDays = ChronoUnit.DAYS.between(order.getPlanEndDate(), today);
                String title = "工单已超期";
                String content = "工单 " + order.getOrderNo() + " 计划完工 " + order.getPlanEndDate()
                        + "，已超期 " + overdueDays + " 天，请尽快处理";
                // 超期可反复出现，内容递进，故不带日期 + 合并刷新
                NotifySendCmd cmd = buildAlert(NotifyLevelEnum.P0, title, content,
                        NotifyBizTypeEnum.PRODUCTION_ORDER.getCode(), order.getId(), order.getOrderNo(),
                        ROUTE_ORDER, DEDUP_ORDER_OVERDUE + order.getId(), true);
                if (order.getCreatedBy() != null) {
                    notifyService.sendToUser(order.getCreatedBy(), cmd);
                }
                notifyService.sendToRole(ROLE_ENGINEER, cmd);
                sent++;
            }
            logSummary("工单已超期", orders.size(), sent);
        });
    }

    /**
     * 工单交期临近：距交期 ≤1 天且完工进度低于 {@code overdue-ratio} → 工单责任人 + 角色 ENGINEER，P1。
     */
    private void scanOrderDueSoon() {
        runPerTenant("工单交期临近", tenantId -> {
            LocalDate today = LocalDate.now();
            List<ProductionOrderDO> orders = productionOrderMapper.selectList(new QueryWrapper<ProductionOrderDO>()
                    .eq("tenant_id", tenantId)
                    .ge("plan_end_date", today)
                    .le("plan_end_date", today.plusDays(1))
                    .notIn("status", ORDER_STATUS_FINISHED, ORDER_STATUS_STOCKED, ORDER_STATUS_CANCELLED)
                    .select("id", "order_no", "plan_end_date", "plan_quantity", "finished_qty", "created_by"));
            double ratio = notifyProperties.getOverdueRatio();
            int hit = 0;
            for (ProductionOrderDO order : orders) {
                BigDecimal planQty = nvl(order.getPlanQuantity());
                if (planQty.compareTo(BigDecimal.ZERO) <= 0) {
                    continue;
                }
                // 完工进度 = 已完工数量 / 计划数量
                BigDecimal progress = nvl(order.getFinishedQty()).divide(planQty, 6, RoundingMode.HALF_UP);
                if (progress.doubleValue() >= ratio) {
                    continue;
                }
                long remainDays = ChronoUnit.DAYS.between(today, order.getPlanEndDate());
                String title = "工单交期临近";
                String content = "工单 " + order.getOrderNo() + " 距交期仅剩 " + remainDays + " 天，完工进度 "
                        + progress.multiply(BigDecimal.valueOf(100)).setScale(0, RoundingMode.DOWN) + "%，请关注";
                // 临近交期随进度变化，合并刷新
                NotifySendCmd cmd = buildAlert(NotifyLevelEnum.P1, title, content,
                        NotifyBizTypeEnum.PRODUCTION_ORDER.getCode(), order.getId(), order.getOrderNo(),
                        ROUTE_ORDER, DEDUP_ORDER_DUE_SOON + order.getId(), true);
                if (order.getCreatedBy() != null) {
                    notifyService.sendToUser(order.getCreatedBy(), cmd);
                }
                notifyService.sendToRole(ROLE_ENGINEER, cmd);
                hit++;
            }
            logSummary("工单交期临近", orders.size(), hit);
        });
    }

    /**
     * 库存低于安全库存：物料现存量合计低于安全库存 → 角色 WAREHOUSE + ADMIN，P0。
     *
     * <p>安全库存挂在物料上，故按物料汇总各仓库/批次现存量后与安全库存比较。</p>
     */
    private void scanStockLow() {
        runPerTenant("库存低于安全库存", tenantId -> {
            List<MaterialDO> materials = materialMapper.selectList(new QueryWrapper<MaterialDO>()
                    .eq("tenant_id", tenantId)
                    .isNotNull("safety_stock")
                    .gt("safety_stock", BigDecimal.ZERO)
                    .select("id", "material_code", "material_name", "unit", "safety_stock"));
            int sent = 0;
            if (!materials.isEmpty()) {
                // 汇总各物料现存量（现存量=各批次 quantity 之和）
                Map<Long, BigDecimal> onHandByMaterial = new HashMap<>();
                for (StockDO stock : stockMapper.selectList(new QueryWrapper<StockDO>()
                        .eq("tenant_id", tenantId)
                        .select("material_id", "quantity"))) {
                    if (stock.getMaterialId() != null) {
                        onHandByMaterial.merge(stock.getMaterialId(), nvl(stock.getQuantity()), BigDecimal::add);
                    }
                }
                String dateTag = LocalDate.now().format(DATE_TAG);
                for (MaterialDO material : materials) {
                    BigDecimal onHand = onHandByMaterial.getOrDefault(material.getId(), BigDecimal.ZERO);
                    if (onHand.compareTo(material.getSafetyStock()) >= 0) {
                        continue;
                    }
                    String unit = material.getUnit() == null ? "" : material.getUnit();
                    String title = "库存低于安全库存";
                    String content = "物料 " + material.getMaterialCode() + " " + material.getMaterialName()
                            + " 现存量 " + qty(onHand) + unit + "，低于安全库存 " + qty(material.getSafetyStock()) + unit;
                    // 同一物料每天最多提醒一次
                    NotifySendCmd cmd = buildAlert(NotifyLevelEnum.P0, title, content,
                            NotifyBizTypeEnum.STOCK.getCode(), material.getId(), material.getMaterialCode(),
                            ROUTE_STOCK, DEDUP_STOCK_LOW + material.getId() + ":" + dateTag, false);
                    notifyService.sendToRole(ROLE_WAREHOUSE, cmd);
                    notifyService.sendToRole(ROLE_ADMIN, cmd);
                    sent++;
                }
            }
            logSummary("库存低于安全库存", materials.size(), sent);
        });
    }

    /**
     * 模具冲次接近上限：累计冲次 ≥ 上限 × {@code mold-stroke-ratio} → 角色 ENGINEER，P1。
     */
    private void scanMoldStroke() {
        runPerTenant("模具冲次接近上限", tenantId -> {
            List<MoldDO> molds = moldMapper.selectList(new QueryWrapper<MoldDO>()
                    .eq("tenant_id", tenantId)
                    .isNotNull("max_stroke")
                    .gt("max_stroke", 0L)
                    // 停用/报废模具不再预警
                    .notIn("status", MOLD_STATUS_STOPPED, MOLD_STATUS_SCRAPPED)
                    .select("id", "mold_code", "mold_name", "max_stroke", "current_stroke"));
            BigDecimal ratio = BigDecimal.valueOf(notifyProperties.getMoldStrokeRatio());
            String dateTag = LocalDate.now().format(DATE_TAG);
            int sent = 0;
            for (MoldDO mold : molds) {
                BigDecimal threshold = BigDecimal.valueOf(mold.getMaxStroke()).multiply(ratio);
                BigDecimal current = BigDecimal.valueOf(mold.getCurrentStroke() == null ? 0L : mold.getCurrentStroke());
                if (current.compareTo(threshold) < 0) {
                    continue;
                }
                String title = "模具冲次接近上限";
                String content = "模具 " + mold.getMoldCode() + " " + mold.getMoldName() + " 累计冲次 " + current
                        + "，已达上限 " + mold.getMaxStroke() + " 的 "
                        + ratio.multiply(BigDecimal.valueOf(100)).setScale(0, RoundingMode.DOWN) + "%，请安排保养";
                // 同一模具每天最多提醒一次
                NotifySendCmd cmd = buildAlert(NotifyLevelEnum.P1, title, content,
                        NotifyBizTypeEnum.MOLD.getCode(), mold.getId(), mold.getMoldCode(),
                        ROUTE_MOLD, DEDUP_MOLD_STROKE + mold.getId() + ":" + dateTag, false);
                notifyService.sendToRole(ROLE_ENGINEER, cmd);
                sent++;
            }
            logSummary("模具冲次接近上限", molds.size(), sent);
        });
    }

    /**
     * 模具保养到期：保养计划已到期（计划日期早于当前）且仍为待办 → 角色 ENGINEER，P1。
     *
     * <p>数据来源 {@code t_mold_maintenance}（原设计方案「上次保养 + 保养周期」在本库中体现为
     * 保养计划的 plan_date 与 status）。</p>
     */
    private void scanMoldMaintenance() {
        runPerTenant("模具保养到期", tenantId -> {
            LocalDate today = LocalDate.now();
            List<MoldMaintenanceDO> plans = moldMaintenanceMapper.selectList(new QueryWrapper<MoldMaintenanceDO>()
                    .eq("tenant_id", tenantId)
                    .eq("status", MOLD_MAINT_STATUS_PENDING)
                    .isNotNull("plan_date")
                    .lt("plan_date", today)
                    .select("id", "mold_id", "plan_date"));
            int sent = 0;
            if (!plans.isEmpty()) {
                // 批量取模具编号/名称，避免逐条查询
                Set<Long> moldIds = new LinkedHashSet<>();
                for (MoldMaintenanceDO plan : plans) {
                    if (plan.getMoldId() != null) {
                        moldIds.add(plan.getMoldId());
                    }
                }
                Map<Long, MoldDO> moldMap = new HashMap<>();
                if (!moldIds.isEmpty()) {
                    for (MoldDO mold : moldMapper.selectList(new QueryWrapper<MoldDO>()
                            .eq("tenant_id", tenantId)
                            .in("id", moldIds)
                            .select("id", "mold_code", "mold_name"))) {
                        moldMap.put(mold.getId(), mold);
                    }
                }
                String dateTag = today.format(DATE_TAG);
                for (MoldMaintenanceDO plan : plans) {
                    MoldDO mold = moldMap.get(plan.getMoldId());
                    if (mold == null) {
                        continue;
                    }
                    long overdueDays = ChronoUnit.DAYS.between(plan.getPlanDate(), today);
                    String title = "模具保养到期";
                    String content = "模具 " + mold.getMoldCode() + " " + mold.getMoldName()
                            + " 保养计划日期 " + plan.getPlanDate() + "，已逾期 " + overdueDays + " 天，请及时保养";
                    // 同一模具每天最多提醒一次
                    NotifySendCmd cmd = buildAlert(NotifyLevelEnum.P1, title, content,
                            NotifyBizTypeEnum.MOLD.getCode(), mold.getId(), mold.getMoldCode(),
                            ROUTE_MOLD, DEDUP_MOLD_MAINT + mold.getId() + ":" + dateTag, false);
                    notifyService.sendToRole(ROLE_ENGINEER, cmd);
                    sent++;
                }
            }
            logSummary("模具保养到期", plans.size(), sent);
        });
    }

    /**
     * 外协超期未回料：约定回料日期早于当前且未回料 → 外协跟单 + 角色 ADMIN，P1。
     */
    private void scanOutsourcingOverdue() {
        runPerTenant("外协超期未回料", tenantId -> {
            LocalDate today = LocalDate.now();
            LocalDate cutoff = today.minusDays(OUTSOURCING_RETURN_OVERDUE_DAYS);
            List<OutsourcingIssueDO> issues = outsourcingIssueMapper.selectList(new QueryWrapper<OutsourcingIssueDO>()
                    .eq("tenant_id", tenantId)
                    .eq("status", OUTSOURCING_STATUS_ACTIVE)
                    .isNotNull("issue_date")
                    .le("issue_date", cutoff)
                    .select("id", "doc_no", "order_id", "issue_date"));
            int sent = 0;
            if (!issues.isEmpty()) {
                // 已回料（status=2）的发料单不预警
                Set<Long> returnedIssueIds = new HashSet<>();
                for (OutsourcingReturnDO returned : outsourcingReturnMapper.selectList(
                        new QueryWrapper<OutsourcingReturnDO>()
                                .eq("tenant_id", tenantId)
                                .eq("status", OUTSOURCING_STATUS_ACTIVE)
                                .isNotNull("issue_id")
                                .select("issue_id"))) {
                    returnedIssueIds.add(returned.getIssueId());
                }
                for (OutsourcingIssueDO issue : issues) {
                    if (returnedIssueIds.contains(issue.getId())) {
                        continue;
                    }
                    long overdueDays = ChronoUnit.DAYS.between(issue.getIssueDate(), today);
                    String title = "外协超期未回料";
                    String content = "外协发料单 " + issue.getDocNo() + " 发料日期 " + issue.getIssueDate()
                            + "，已超期 " + overdueDays + " 天仍未回料，请催办供方";
                    // 超期可反复出现，合并刷新
                    NotifySendCmd cmd = buildAlert(NotifyLevelEnum.P1, title, content,
                            NotifyBizTypeEnum.OUTSOURCING_ISSUE.getCode(), issue.getId(), issue.getDocNo(),
                            ROUTE_OUTSOURCING_ISSUE, DEDUP_OUTSOURCING_OVERDUE + issue.getId(), true);
                    // 表内无「外协跟单」责任人字段，仅广播 ADMIN
                    notifyService.sendToRole(ROLE_ADMIN, cmd);
                    sent++;
                }
            }
            logSummary("外协超期未回料", issues.size(), sent);
        });
    }

    /**
     * 不良率超阈值：单工单不良率高于 {@code defect-rate-threshold} → 角色 ENGINEER + ADMIN，P1。
     *
     * <p>不良率 = 不良数量 /（已完工数量 + 不良数量），仅在近 {@code DEFECT_RATE_LOOKBACK_DAYS} 天内
     * 的工单中扫描，避免全表扫描历史数据。</p>
     */
    private void scanDefectRate() {
        runPerTenant("不良率超阈值", tenantId -> {
            LocalDate today = LocalDate.now();
            List<ProductionOrderDO> orders = productionOrderMapper.selectList(new QueryWrapper<ProductionOrderDO>()
                    .eq("tenant_id", tenantId)
                    .gt("defect_qty", BigDecimal.ZERO)
                    .ne("status", ORDER_STATUS_CANCELLED)
                    .ge("created_at", today.minusDays(DEFECT_RATE_LOOKBACK_DAYS).atStartOfDay())
                    .select("id", "order_no", "finished_qty", "defect_qty"));
            BigDecimal threshold = BigDecimal.valueOf(notifyProperties.getDefectRateThreshold());
            String dateTag = today.format(DATE_TAG);
            int sent = 0;
            for (ProductionOrderDO order : orders) {
                BigDecimal defectQty = nvl(order.getDefectQty());
                BigDecimal totalQty = nvl(order.getFinishedQty()).add(defectQty);
                if (totalQty.compareTo(BigDecimal.ZERO) <= 0) {
                    continue;
                }
                BigDecimal rate = defectQty.divide(totalQty, 6, RoundingMode.HALF_UP);
                if (rate.compareTo(threshold) <= 0) {
                    continue;
                }
                String title = "不良率超阈值";
                String content = "工单 " + order.getOrderNo() + " 不良率 "
                        + rate.multiply(BigDecimal.valueOf(100)).setScale(2, RoundingMode.HALF_UP)
                        + "%，已超过阈值 " + threshold.multiply(BigDecimal.valueOf(100)).stripTrailingZeros().toPlainString()
                        + "%，请关注质量";
                // 同一工单每天最多提醒一次
                NotifySendCmd cmd = buildAlert(NotifyLevelEnum.P1, title, content,
                        NotifyBizTypeEnum.PRODUCTION_ORDER.getCode(), order.getId(), order.getOrderNo(),
                        ROUTE_DEFECT, DEDUP_DEFECT_RATE + order.getId() + ":" + dateTag, false);
                notifyService.sendToRole(ROLE_ENGINEER, cmd);
                notifyService.sendToRole(ROLE_ADMIN, cmd);
                sent++;
            }
            logSummary("不良率超阈值", orders.size(), sent);
        });
    }

    /**
     * 余料待处置：可用余料入库超过 {@code jinxu.mes.notify.remnant-idle-days} 天仍未被领用/报废
     * → 角色 WAREHOUSE，P2（待办类，不带日期，办结前一直挂）。
     *
     * <p>数据来源 {@code t_remnant}（status=1 可用），入库时间取 {@code created_at}。
     * 余料被领用/报废后由 {@code RemnantService} 调用 {@link NotifyService#revoke(String)} 关闭待办。</p>
     */
    private void scanRemnantIdle() {
        runPerTenant("余料待处置", tenantId -> {
            LocalDate today = LocalDate.now();
            // 入库时间早于「今天 - 空闲天数」的可用余料判定为待处置
            LocalDate cutoff = today.minusDays(notifyProperties.getRemnantIdleDays());
            List<RemnantDO> remnants = remnantMapper.selectList(new QueryWrapper<RemnantDO>()
                    .eq("tenant_id", tenantId)
                    .eq("status", REMNANT_STATUS_AVAILABLE)
                    .isNotNull("created_at")
                    .le("created_at", cutoff.atStartOfDay())
                    .select("id", "remnant_no", "material_grade", "created_at"));
            int sent = 0;
            for (RemnantDO remnant : remnants) {
                LocalDateTime createdAt = remnant.getCreatedAt();
                long idleDays = createdAt == null ? notifyProperties.getRemnantIdleDays()
                        : ChronoUnit.DAYS.between(createdAt.toLocalDate(), today);
                String grade = remnant.getMaterialGrade() == null ? "" : remnant.getMaterialGrade();
                String title = "余料待处置";
                String content = "余料 " + remnant.getRemnantNo() + "（材质 " + grade + "）已入库 "
                        + idleDays + " 天仍未处置，请尽快领用或报废";
                // 待办类：不带日期，办结前一直挂；冲突合并刷新避免重复
                NotifySendCmd cmd = buildTodo(NotifyLevelEnum.P2, title, content,
                        NotifyBizTypeEnum.REMNANT.getCode(), remnant.getId(), remnant.getRemnantNo(),
                        ROUTE_REMNANT, DEDUP_REMNANT_IDLE + remnant.getId());
                notifyService.sendToRole(ROLE_WAREHOUSE, cmd);
                sent++;
            }
            logSummary("余料待处置", remnants.size(), sent);
        });
    }

    // ==================== 私有：通用 ====================

    /**
     * 遍历全部正常租户执行扫描动作，逐租户显式设置 {@link TenantContext} 并在 finally 中清理。
     *
     * <p>每租户独立 try/catch：单租户失败只记 error 日志，不影响其余租户与其他扫描方法。</p>
     *
     * @param scanName 扫描名称（日志用）
     * @param action   租户内扫描动作，入参为 tenantId
     */
    private void runPerTenant(String scanName, Consumer<Long> action) {
        List<TenantDO> tenants;
        try {
            tenants = tenantMapper.selectList(new QueryWrapper<TenantDO>().eq("status", 1));
        } catch (Exception e) {
            log.error("[NotifyScan] {} 查询租户列表失败，跳过本次扫描", scanName, e);
            return;
        }
        List<Long> tenantIds = new ArrayList<>();
        for (TenantDO tenant : tenants) {
            if (tenant != null && tenant.getId() != null) {
                tenantIds.add(tenant.getId());
            }
        }
        if (tenantIds.isEmpty()) {
            log.warn("[NotifyScan] {} 无可用租户，跳过", scanName);
            return;
        }
        for (Long tenantId : tenantIds) {
            try {
                TenantContext.setTenantId(tenantId);
                action.accept(tenantId);
            } catch (Exception e) {
                log.error("[NotifyScan] {} 租户 {} 扫描异常", scanName, tenantId, e);
            } finally {
                // 线程复用必须清理，避免下个租户/任务读到脏上下文
                TenantContext.clear();
            }
        }
    }

    /** 组装预警投递命令（分类固定 ALERT，处理状态固定 NONE） */
    private NotifySendCmd buildAlert(NotifyLevelEnum level, String title, String content, String bizType,
                                     Long bizId, String bizNo, String route, String dedupKey, boolean merge) {
        return NotifySendCmd.builder()
                .category(NotifyCategoryEnum.ALERT)
                .level(level)
                .title(title)
                .content(content)
                .bizType(bizType)
                .bizId(bizId)
                .bizNo(bizNo)
                .route(route)
                .dedupKey(dedupKey)
                .handleStatus(NotifyHandleStatusEnum.NONE)
                .mergeOnConflict(merge)
                .build();
    }

    /** 组装待办投递命令（分类固定 TODO，处理状态固定 PENDING，冲突合并刷新） */
    private NotifySendCmd buildTodo(NotifyLevelEnum level, String title, String content, String bizType,
                                    Long bizId, String bizNo, String route, String dedupKey) {
        return NotifySendCmd.builder()
                .category(NotifyCategoryEnum.TODO)
                .level(level)
                .title(title)
                .content(content)
                .bizType(bizType)
                .bizId(bizId)
                .bizNo(bizNo)
                .route(route)
                .dedupKey(dedupKey)
                .handleStatus(NotifyHandleStatusEnum.PENDING)
                .mergeOnConflict(true)
                .build();
    }

    /** 单次扫描结果日志（扫描条数 + 生成通知条数） */
    private void logSummary(String scanName, int scanned, int sent) {
        if (sent > 0) {
            log.info("[NotifyScan] {} 扫描 {} 条，生成预警 {} 条", scanName, scanned, sent);
        } else {
            log.debug("[NotifyScan] {} 扫描 {} 条，无命中", scanName, scanned);
        }
    }

    /** BigDecimal 兜底 0 */
    private static BigDecimal nvl(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    /** 数量展示：去尾零，null 视为 0 */
    private static String qty(BigDecimal value) {
        return value == null ? "0" : value.stripTrailingZeros().toPlainString();
    }
}
