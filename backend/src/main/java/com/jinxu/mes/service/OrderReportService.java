package com.jinxu.mes.service;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jinxu.mes.assembler.OrderReportAssembler;
import com.jinxu.mes.common.exception.BizException;
import com.jinxu.mes.common.exception.NotFoundException;
import com.jinxu.mes.common.exception.ErrorMsg;
import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.dto.OrderReportCreateDTO;
import com.jinxu.mes.entity.DefectReasonDO;
import com.jinxu.mes.entity.DefectRecordDO;
import com.jinxu.mes.entity.OrderReportDO;
import com.jinxu.mes.entity.OrderTaskDO;
import com.jinxu.mes.entity.ProductionOrderDO;
import com.jinxu.mes.enums.FlowActionEnum;
import com.jinxu.mes.enums.FlowBizTypeEnum;
import com.jinxu.mes.mapper.DefectReasonMapper;
import com.jinxu.mes.mapper.DefectRecordMapper;
import com.jinxu.mes.mapper.OrderReportMapper;
import com.jinxu.mes.mapper.OrderTaskMapper;
import com.jinxu.mes.mapper.ProductionOrderMapper;
import com.jinxu.mes.tenant.TenantContext;
import com.jinxu.mes.vo.OrderReportVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * ★ 报工服务（工人 H5 / 后台共用）
 * 一条报工同一事务内：写报工记录 + 累加派工任务已完成 + 累加工单已完工/不良数量
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderReportService {

    private final OrderReportMapper reportMapper;
    private final OrderTaskMapper orderTaskMapper;
    private final ProductionOrderMapper orderMapper;
    private final OrderReportAssembler reportAssembler;
    private final WageRecordService wageRecordService;
    private final FlowLogService flowLogService;
    private final JdbcTemplate jdbcTemplate;
    private final DefectReasonMapper defectReasonMapper;
    private final DefectRecordMapper defectRecordMapper;

    /** 工单状态：生产中（仅该状态可报工） */
    private static final int ORDER_STATUS_PROCESSING = 2;

    /** 派工任务状态：进行中（仅该状态可报工） */
    private static final int TASK_STATUS_PROCESSING = 2;

    /**
     * 报工（并发安全）
     * <p>先对工单行（及派工任务行）加 FOR UPDATE 行锁并校验状态与超报，再写报工记录、原子累加数量。</p>
     */
    @Transactional
    public OrderReportVO create(OrderReportCreateDTO dto) {
        Long orderId = dto.getOrderId();
        Long taskId = dto.getTaskId();
        BigDecimal finishQty = dto.getFinishQty();
        BigDecimal defectQty = dto.getDefectQty();
        String remark = dto.getRemark();

        if (orderId == null) throw new BizException(ErrorMsg.ORDER_ID_REQUIRED);
        if (finishQty == null || finishQty.compareTo(BigDecimal.ZERO) < 0) {
            throw new BizException(ErrorMsg.QUALIFIED_QTY_INVALID);
        }
        Long tenantId = TenantContext.getTenantId();

        // 0. 幂等：同一请求号已入账则直接返回原记录（覆盖网络重试 / 离线队列补传）
        OrderReportDO replayed = findByRequestId(tenantId, dto.getRequestId());
        if (replayed != null) {
            log.info("报工幂等命中: requestId={}, reportId={}", dto.getRequestId(), replayed.getId());
            return reportAssembler.toVO(replayed);
        }

        ProductionOrderDO order = orderMapper.selectById(orderId);
        if (order == null || !order.getTenantId().equals(tenantId)) {
            throw new NotFoundException(ErrorMsg.ORDER_NOT_FOUND);
        }

        BigDecimal fQty = finishQty;
        BigDecimal dQty = defectQty == null ? BigDecimal.ZERO : defectQty;
        BigDecimal rQty = dto.getReworkQty() == null ? BigDecimal.ZERO : dto.getReworkQty();
        if (dQty.compareTo(BigDecimal.ZERO) < 0) {
            throw new BizException(ErrorMsg.REPORT_DEFECT_QTY_INVALID);
        }
        if (rQty.compareTo(BigDecimal.ZERO) < 0) {
            throw new BizException(ErrorMsg.REPORT_DEFECT_QTY_INVALID);
        }
        // 不良数量 > 0 时必须指定不良原因，且原因须归属当前租户，保证不良记录可追溯联动
        if (dQty.compareTo(BigDecimal.ZERO) > 0) {
            if (dto.getDefectReasonId() == null) {
                throw new BizException(ErrorMsg.DEFECT_REASON_REQUIRED);
            }
            DefectReasonDO reason = defectReasonMapper.selectById(dto.getDefectReasonId());
            if (reason == null || !tenantId.equals(reason.getTenantId())) {
                throw new BizException(ErrorMsg.DEFECT_REASON_NOT_FOUND);
            }
        }

        // 1. 工单行加锁：并发报工串行化，并做状态 / 超报校验
        Map<String, Object> orderRow = jdbcTemplate.queryForList(
                        "SELECT plan_quantity, finished_qty, defect_qty, status FROM t_production_order " +
                                "WHERE id = ? AND tenant_id = ? AND is_deleted = false FOR UPDATE",
                        orderId, tenantId)
                .stream().findFirst().orElse(null);
        if (orderRow == null) {
            throw new NotFoundException(ErrorMsg.ORDER_NOT_FOUND);
        }
        // 0.1 并发兜底：并发重试可能同时通过首次幂等检查，拿到工单行锁后再确认一次
        OrderReportDO concurrentReplay = findByRequestId(tenantId, dto.getRequestId());
        if (concurrentReplay != null) {
            return reportAssembler.toVO(concurrentReplay);
        }
        Integer orderStatus = toInt(orderRow.get("status"));
        if (orderStatus == null || orderStatus != ORDER_STATUS_PROCESSING) {
            throw new BizException(ErrorMsg.REPORT_ORDER_STATUS_NOT_ALLOWED);
        }
        BigDecimal orderPlanQty = asDecimal(orderRow.get("plan_quantity"));
        BigDecimal orderFinishedQty = nvl(asDecimal(orderRow.get("finished_qty")));
        if (orderPlanQty != null && orderFinishedQty.add(fQty).compareTo(orderPlanQty) > 0) {
            throw new BizException(ErrorMsg.REPORT_QTY_EXCEED_PLAN);
        }

        // 2. 指定任务时：任务行加锁 + 归属 / 状态 / 任务级超报校验
        OrderTaskDO task = null;
        if (taskId != null) {
            Map<String, Object> taskRow = jdbcTemplate.queryForList(
                            "SELECT order_id, plan_quantity, finished_qty, status FROM t_order_task " +
                                    "WHERE id = ? AND tenant_id = ? AND is_deleted = false FOR UPDATE",
                            taskId, tenantId)
                    .stream().findFirst().orElse(null);
            if (taskRow == null) {
                throw new NotFoundException(ErrorMsg.REPORT_TASK_NOT_FOUND);
            }
            if (!orderId.equals(toLong(taskRow.get("order_id")))) {
                throw new BizException(ErrorMsg.REPORT_TASK_ORDER_MISMATCH);
            }
            Integer taskStatus = toInt(taskRow.get("status"));
            if (taskStatus == null || taskStatus != TASK_STATUS_PROCESSING) {
                throw new BizException(ErrorMsg.REPORT_TASK_STATUS_NOT_ALLOWED);
            }
            BigDecimal taskPlanQty = asDecimal(taskRow.get("plan_quantity"));
            BigDecimal taskFinishedQty = nvl(asDecimal(taskRow.get("finished_qty")));
            if (taskPlanQty != null && taskFinishedQty.add(fQty).compareTo(taskPlanQty) > 0) {
                throw new BizException(ErrorMsg.REPORT_QTY_EXCEED_PLAN);
            }
            // 任务实体（取锁内行最新值）：用于工序 / 负责人 / 工序名快照
            task = orderTaskMapper.selectById(taskId);
        }

        // 3. 写报工记录（id 由 MP 回填，供计件工资幂等去重使用）
        OrderReportDO report = reportAssembler.toDO(dto);
        report.setOrderId(orderId);
        report.setTaskId(taskId);
        report.setReporterId(currentUserId());
        report.setFinishQty(fQty);
        report.setDefectQty(dQty);
        report.setReworkQty(rQty);
        report.setDurationMin(dto.getDurationMin());
        report.setReportTime(LocalDateTime.now());
        report.setRequestId(dto.getRequestId());
        try {
            reportMapper.insert(report);
        } catch (DuplicateKeyException e) {
            // 唯一索引兜底（uk_order_report_request）：并发重复提交时返回已入账记录
            OrderReportDO existed = findByRequestId(tenantId, dto.getRequestId());
            if (existed != null) {
                return reportAssembler.toVO(existed);
            }
            throw e;
        }

        // 3.5 不良数量 > 0：联动生成不良记录（关联工单 + 不良原因字典），保证报工不良可追溯
        if (dQty.compareTo(BigDecimal.ZERO) > 0) {
            DefectRecordDO defect = new DefectRecordDO();
            defect.setTenantId(tenantId);
            defect.setOrderId(orderId);
            defect.setDefectReasonId(dto.getDefectReasonId());
            defect.setDefectDesc(dto.getDefectDesc());
            defect.setDefectQty(dQty);
            defect.setReporterId(report.getReporterId());
            defect.setReportTime(report.getReportTime());
            defectRecordMapper.insert(defect);
        }

        // 4. 条件原子累加派工任务数量（持锁后仍带 status 条件，防御并发状态变更；不再「读出实体→updateById」）
        if (task != null) {
            int taskAffected = jdbcTemplate.update(
                    "UPDATE t_order_task SET finished_qty = finished_qty + ?, defect_qty = defect_qty + ?, updated_at = now() " +
                            "WHERE id = ? AND status = ? AND is_deleted = false",
                    fQty, dQty, taskId, TASK_STATUS_PROCESSING);
            if (taskAffected != 1) {
                throw new BizException(ErrorMsg.REPORT_TASK_STATUS_NOT_ALLOWED);
            }
        }

        // 4.5 报工自动计件：任务有工序与负责人时按工序工价生成计件工资（带报工记录ID，同一报工不重复计件）
        if (task != null && task.getProcessId() != null && task.getAssigneeId() != null) {
            wageRecordService.autoGenerateByReport(tenantId, task.getAssigneeId(), orderId,
                    task.getProcessId(), fQty, report.getReportTime(), "报工自动生成", report.getId());
        }

        // 5. 条件原子累加工单已完工 / 不良数量
        int orderAffected = jdbcTemplate.update(
                "UPDATE t_production_order SET finished_qty = finished_qty + ?, defect_qty = defect_qty + ?, updated_at = now() " +
                        "WHERE id = ? AND status = ? AND is_deleted = false",
                fQty, dQty, orderId, ORDER_STATUS_PROCESSING);
        if (orderAffected != 1) {
            throw new BizException(ErrorMsg.REPORT_ORDER_STATUS_NOT_ALLOWED);
        }

        // 报工留痕（与业务同一事务）：工序名 + 完工数 + 不良数
        String processName = task == null ? null : task.getProcessNameSnapshot();
        flowLogService.recordAction(FlowBizTypeEnum.ORDER_REPORT, report.getId(), order.getOrderNo(),
                FlowActionEnum.REPORT,
                "工序=" + (processName == null ? "-" : processName) + "，完工数=" + fQty + "，不良数=" + dQty);
        log.info("报工成功: order={}, task={}, 合格={}, 不良={}", order.getOrderNo(), taskId, fQty, dQty);
        return reportAssembler.toVO(report);
    }

    /**
     * 分页查询报工记录（可按工单过滤）
     */
    public PageResult<OrderReportVO> page(long page, long pageSize, Long orderId) {
        QueryWrapper<OrderReportDO> qw = new QueryWrapper<>();
        qw.eq("tenant_id", TenantContext.getTenantId());
        if (orderId != null) {
            qw.eq("order_id", orderId);
        }
        qw.orderByDesc("report_time");
        Page<OrderReportDO> p = reportMapper.selectPage(Page.of(page, pageSize), qw);
        return PageResult.of(reportAssembler.toVOList(p.getRecords()), p.getTotal(), page, pageSize);
    }

    /**
     * 某工单的全部报工记录
     */
    public List<OrderReportVO> byOrder(Long orderId) {
        List<OrderReportDO> list = reportMapper.selectList(
                new QueryWrapper<OrderReportDO>()
                        .eq("tenant_id", TenantContext.getTenantId())
                        .eq("order_id", orderId)
                        .orderByDesc("report_time"));
        return reportAssembler.toVOList(list);
    }

    /**
     * 按客户端请求号查询已入账的报工记录（幂等键）
     *
     * @param tenantId  租户
     * @param requestId 客户端请求号，空值不参与幂等
     * @return 已入账记录；不存在返回 null
     */
    public OrderReportDO findByRequestId(Long tenantId, String requestId) {
        if (requestId == null || requestId.isBlank()) {
            return null;
        }
        return reportMapper.selectOne(new QueryWrapper<OrderReportDO>()
                .eq("tenant_id", tenantId)
                .eq("request_id", requestId)
                .last("limit 1"));
    }

    /**
     * 按幂等键查询已入账报工（返回 VO），供 PDA 完工/报工重试直接复用结果
     *
     * @param requestId 客户端请求号
     * @return 已入账报工；不存在返回 null
     */
    public OrderReportVO findByIdempotentKey(String requestId) {
        OrderReportDO existed = findByRequestId(TenantContext.getTenantId(), requestId);
        return existed == null ? null : reportAssembler.toVO(existed);
    }

    // ========= 私有 =========

    private Long currentUserId() {
        try {
            return StpUtil.getLoginIdAsLong();
        } catch (Exception e) {
            return null;
        }
    }

    private BigDecimal nvl(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    private static Integer toInt(Object o) {
        return o == null ? null : ((Number) o).intValue();
    }

    private static Long toLong(Object o) {
        return o == null ? null : ((Number) o).longValue();
    }

    private static BigDecimal asDecimal(Object o) {
        if (o == null) return null;
        if (o instanceof BigDecimal bd) return bd;
        return new BigDecimal(o.toString());
    }
}
