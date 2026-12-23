package com.jinxu.mes.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jinxu.mes.assembler.WageRecordAssembler;
import com.jinxu.mes.common.exception.BizException;
import com.jinxu.mes.common.exception.NotFoundException;
import com.jinxu.mes.common.exception.ErrorMsg;
import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.config.PieceworkProperties;
import com.jinxu.mes.dto.WageRecordSaveDTO;
import com.jinxu.mes.entity.ProcessDO;
import com.jinxu.mes.entity.ProductionOrderDO;
import com.jinxu.mes.entity.UserDO;
import com.jinxu.mes.entity.WageRecordDO;
import com.jinxu.mes.enums.FlowActionEnum;
import com.jinxu.mes.enums.FlowBizTypeEnum;
import com.jinxu.mes.mapper.ProcessMapper;
import com.jinxu.mes.mapper.ProductionOrderMapper;
import com.jinxu.mes.mapper.UserMapper;
import com.jinxu.mes.mapper.WageRecordMapper;
import com.jinxu.mes.tenant.TenantContext;
import com.jinxu.mes.vo.MyWageItemVO;
import com.jinxu.mes.vo.MyWageVO;
import com.jinxu.mes.vo.WageRecordVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 计件工资单服务
 * <p>period（yyyy-MM）与员工必填，金额由后端 = 完成数量 × 单价 计算回填；表无逻辑删除列，删除为真删。
 * 此外提供报工自动计件能力：报工关联派工任务且工序工价大于 0 时，自动生成计件工资记录。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WageRecordService {

    /** 资源名称（错误文案用） */
    private static final String RESOURCE_NAME = "计件工资单";

    /** 金额保留小数位 */
    private static final int AMOUNT_SCALE = 2;

    /** 工资期间格式 yyyy-MM */
    private static final DateTimeFormatter PERIOD_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM");

    private final WageRecordMapper wageRecordMapper;
    private final UserMapper userMapper;
    private final ProductionOrderMapper productionOrderMapper;
    private final ProcessMapper processMapper;
    private final WageRecordAssembler wageRecordAssembler;
    private final PieceworkProperties pieceworkProperties;
    private final FlowLogService flowLogService;
    private final JdbcTemplate jdbcTemplate;

    /**
     * 分页查询（支持 keyword：期间或员工姓名模糊；period 精确筛选；租户隔离，id 倒序）
     */
    public PageResult<WageRecordVO> page(long page, long pageSize, String keyword, String period) {
        Long tenantId = TenantContext.getTenantId();
        QueryWrapper<WageRecordDO> qw = new QueryWrapper<>();
        qw.eq("tenant_id", tenantId);
        if (period != null && !period.isBlank()) {
            qw.eq("period", period);
        }
        if (keyword != null && !keyword.isBlank()) {
            List<Long> userIds = matchUserIds(tenantId, keyword);
            qw.and(w -> {
                w.like("period", keyword);
                if (!userIds.isEmpty()) {
                    w.or().in("user_id", userIds);
                }
            });
        }
        qw.orderByDesc("id");
        Page<WageRecordDO> p = wageRecordMapper.selectPage(Page.of(page, pageSize), qw);
        return PageResult.of(fillNames(p.getRecords()), p.getTotal(), page, pageSize);
    }

    /**
     * 详情（跨租户不可见）
     */
    public WageRecordVO getById(Long id) {
        WageRecordDO d = requireOwned(id);
        return fillNames(List.of(d)).get(0);
    }

    /**
     * 新增或更新（amount 由后端按 完成数量 × 单价 计算）
     */
    @Transactional
    public WageRecordVO save(WageRecordSaveDTO dto) {
        WageRecordDO entity = wageRecordAssembler.toDO(dto);
        Long tenantId = TenantContext.getTenantId();
        entity.setAmount(calcAmount(entity.getFinishQty(), entity.getUnitPrice()));
        // 是否新增：id 为空视为新建，用于区分操作日志动作
        boolean isNew = entity.getId() == null;
        if (isNew) {
            entity.setTenantId(tenantId);
            wageRecordMapper.insert(entity);
        } else {
            requireOwned(entity.getId());
            wageRecordMapper.updateById(entity);
        }
        WageRecordVO vo = fillNames(List.of(entity)).get(0);
        // 单据操作日志：计件工资单无状态，用关键动作记录，落库成功后与业务同事务（无单号，bizNo 传 null）
        flowLogService.recordAction(FlowBizTypeEnum.WAGE_RECORD, entity.getId(), null,
                isNew ? FlowActionEnum.CREATE : FlowActionEnum.UPDATE,
                isNew ? "新增计件工资单" : "修改计件工资单");
        return vo;
    }

    /**
     * 删除（表无 is_deleted，真删）
     */
    @Transactional
    public void delete(Long id) {
        requireOwned(id);
        wageRecordMapper.deleteById(id);
        // 单据操作日志：删除落库成功后记录；无单号，bizNo 传 null，与业务同事务
        flowLogService.recordAction(FlowBizTypeEnum.WAGE_RECORD, id, null,
                FlowActionEnum.DELETE, "删除计件工资单");
    }

    /**
     * 查询指定员工在指定工资期间的计件工资汇总与明细。
     *
     * @param userId 员工用户ID
     * @param period 工资期间（yyyy-MM），为空时取当前月
     * @return 汇总 + 明细
     */
    public MyWageVO myWage(Long userId, String period) {
        // 期间：为空取当前月；非空严格校验 yyyy-MM，非法格式抛业务异常
        String effectivePeriod = resolvePeriod(period);
        MyWageVO vo = new MyWageVO();
        vo.setPeriod(effectivePeriod);
        vo.setTotalAmount(BigDecimal.ZERO);
        vo.setTotalFinishQty(BigDecimal.ZERO);
        vo.setRecordCount(0);
        vo.setItems(Collections.emptyList());
        // 员工为空视为无数据，直接返回空结果（不抛异常）
        if (userId == null) {
            return vo;
        }
        // 仅查当前租户、本人、指定期间的记录；显式列，禁止 SELECT *；按 id 升序
        QueryWrapper<WageRecordDO> qw = new QueryWrapper<>();
        qw.select("id", "order_id", "process_id", "finish_qty", "unit_price", "amount", "remark")
                .eq("tenant_id", TenantContext.getTenantId())
                .eq("user_id", userId)
                .eq("period", effectivePeriod)
                .orderByAsc("id");
        List<WageRecordDO> records = wageRecordMapper.selectList(qw);
        if (records.isEmpty()) {
            return vo;
        }
        // 批量回填工单号 / 工序名称（取集合一次性查询，避免 N+1）
        Map<Long, String> orderNoMap = batchOrderNos(records);
        Map<Long, String> processNameMap = batchProcessNames(records);
        List<MyWageItemVO> items = new ArrayList<>(records.size());
        BigDecimal totalAmount = BigDecimal.ZERO;
        BigDecimal totalFinishQty = BigDecimal.ZERO;
        for (WageRecordDO record : records) {
            MyWageItemVO item = new MyWageItemVO();
            item.setId(record.getId());
            item.setOrderId(record.getOrderId());
            item.setOrderNo(orderNoMap.get(record.getOrderId()));
            item.setProcessId(record.getProcessId());
            item.setProcessName(processNameMap.get(record.getProcessId()));
            item.setFinishQty(record.getFinishQty());
            item.setUnitPrice(record.getUnitPrice());
            item.setAmount(record.getAmount());
            item.setRemark(record.getRemark());
            items.add(item);
            // 汇总：null 视为 0（nvl 处理）
            if (record.getAmount() != null) {
                totalAmount = totalAmount.add(record.getAmount());
            }
            if (record.getFinishQty() != null) {
                totalFinishQty = totalFinishQty.add(record.getFinishQty());
            }
        }
        vo.setTotalAmount(totalAmount);
        vo.setTotalFinishQty(totalFinishQty);
        vo.setRecordCount(items.size());
        vo.setItems(items);
        return vo;
    }

    /** 解析工资期间：为空取当前月，非空严格校验 yyyy-MM（非法格式抛业务异常） */
    private String resolvePeriod(String period) {
        if (period == null || period.isBlank()) {
            return LocalDateTime.now().format(PERIOD_FORMATTER);
        }
        try {
            return YearMonth.parse(period, PERIOD_FORMATTER).format(PERIOD_FORMATTER);
        } catch (DateTimeParseException e) {
            throw new BizException(ErrorMsg.WAGE_PERIOD_FORMAT_INVALID);
        }
    }

    /** 批量回填工单号：按 orderId 集合一次性查询 */
    private Map<Long, String> batchOrderNos(List<WageRecordDO> records) {
        Map<Long, String> orderNoMap = new HashMap<>();
        Set<Long> orderIds = records.stream().map(WageRecordDO::getOrderId)
                .filter(java.util.Objects::nonNull).collect(Collectors.toSet());
        if (!orderIds.isEmpty()) {
            for (ProductionOrderDO o : productionOrderMapper.selectBatchIds(orderIds)) {
                orderNoMap.put(o.getId(), o.getOrderNo());
            }
        }
        return orderNoMap;
    }

    /** 批量回填工序名称：按 processId 集合一次性查询 */
    private Map<Long, String> batchProcessNames(List<WageRecordDO> records) {
        Map<Long, String> processNameMap = new HashMap<>();
        Set<Long> processIds = records.stream().map(WageRecordDO::getProcessId)
                .filter(java.util.Objects::nonNull).collect(Collectors.toSet());
        if (!processIds.isEmpty()) {
            for (ProcessDO p : processMapper.selectBatchIds(processIds)) {
                processNameMap.put(p.getId(), p.getProcessName());
            }
        }
        return processNameMap;
    }

    /**
     * 报工自动计件：按工序工价生成计件工资记录。
     *
     * @param tenantId    租户ID
     * @param userId      员工用户ID（任务负责人）
     * @param orderId     工单ID
     * @param processId   工序ID
     * @param finishQty   本次合格数量
     * @param reportTime  报工时间（用于推导工资期间）
     * @param remark      备注
     * @param reportId    报工记录ID（非空时以唯一索引 uk_wage_report(tenant_id, report_id) 幂等去重，同一报工只计件一次）
     * @return 生成的工资记录ID；不满足生成条件或该报工已计件时返回 null
     */
    @Transactional
    public Long autoGenerateByReport(Long tenantId, Long userId, Long orderId, Long processId,
                                     BigDecimal finishQty, LocalDateTime reportTime, String remark, Long reportId) {
        // 总开关关闭，直接跳过
        if (!pieceworkProperties.isAutoEnabled()) {
            return null;
        }
        // 任一必填缺失，按正常业务跳过（不抛异常）
        if (tenantId == null || userId == null || processId == null
                || finishQty == null || finishQty.compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }
        // 查工序，并校验租户一致
        ProcessDO process = processMapper.selectById(processId);
        if (process == null || !tenantId.equals(process.getTenantId())) {
            return null;
        }
        // 工序未配置工价或工价非正数，不生成计件工资
        BigDecimal unitPrice = process.getUnitPrice();
        if (unitPrice == null || unitPrice.compareTo(BigDecimal.ZERO) <= 0) {
            log.debug("报工自动计件跳过：工序无有效工价, processId={}, unitPrice={}", processId, unitPrice);
            return null;
        }
        // 工资期间取报工月（yyyy-MM），报工时间为空时兜底用当前时间
        LocalDateTime effectiveTime = reportTime == null ? LocalDateTime.now() : reportTime;
        String period = effectiveTime.format(PERIOD_FORMATTER);
        BigDecimal amount = calcAmount(finishQty, unitPrice);

        Long wageId;
        if (reportId == null) {
            // 无报工ID：普通插入（无冲突目标，保持原有行为）
            wageId = jdbcTemplate.queryForObject(
                    "INSERT INTO t_wage_record (tenant_id, period, user_id, order_id, process_id, finish_qty, unit_price, amount, remark) " +
                            "VALUES (?,?,?,?,?,?,?,?,?) RETURNING id",
                    Long.class,
                    tenantId, period, userId, orderId, processId, finishQty, unitPrice, amount, remark);
        } else {
            // 有报工ID：命中部分唯一索引 uk_wage_report(tenant_id, report_id) WHERE report_id IS NOT NULL 时静默跳过
            List<Long> ids = jdbcTemplate.query(
                    "INSERT INTO t_wage_record (tenant_id, period, user_id, order_id, process_id, finish_qty, unit_price, amount, remark, report_id) " +
                            "VALUES (?,?,?,?,?,?,?,?,?,?) " +
                            "ON CONFLICT (tenant_id, report_id) WHERE report_id IS NOT NULL DO NOTHING RETURNING id",
                    (rs, rowNum) -> rs.getLong(1),
                    tenantId, period, userId, orderId, processId, finishQty, unitPrice, amount, remark, reportId);
            if (ids.isEmpty()) {
                log.info("报工自动计件跳过：该报工已生成计件工资, reportId={}", reportId);
                return null;
            }
            wageId = ids.get(0);
        }

        log.info("报工自动计件: user={}, order={}, process={}, 数量={}, 单价={}, 金额={}",
                userId, orderId, processId, finishQty, unitPrice, amount);
        // 单据操作日志：报工联动自动生成计件工资，系统自动触发，与业务同事务
        flowLogService.recordSystemAction(FlowBizTypeEnum.WAGE_RECORD, wageId, null,
                FlowActionEnum.CREATE,
                "报工自动计件：工单ID=" + orderId + "，工序ID=" + processId
                        + "，数量=" + finishQty + "，金额=" + amount);
        return wageId;
    }

    /** 计算计件金额 = 完成数量 × 单价（四舍五入保留 2 位） */
    private BigDecimal calcAmount(BigDecimal finishQty, BigDecimal unitPrice) {
        if (finishQty == null || unitPrice == null) {
            return BigDecimal.ZERO;
        }
        return finishQty.multiply(unitPrice).setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
    }

    /** 校验记录存在且属于当前租户 */
    private WageRecordDO requireOwned(Long id) {
        WageRecordDO d = wageRecordMapper.selectById(id);
        if (d == null || !TenantContext.getTenantId().equals(d.getTenantId())) {
            throw new NotFoundException(ErrorMsg.basicNotFound(RESOURCE_NAME));
        }
        return d;
    }

    /** 关键字匹配当前租户下的用户（用户名/姓名模糊），返回用户ID列表 */
    private List<Long> matchUserIds(Long tenantId, String keyword) {
        return userMapper.selectList(new QueryWrapper<UserDO>()
                        .eq("tenant_id", tenantId)
                        .and(w -> w.like("username", keyword).or().like("real_name", keyword)))
                .stream()
                .map(UserDO::getId)
                .collect(Collectors.toList());
    }

    /** 批量回填员工姓名 / 工单号 / 工序名称 */
    private List<WageRecordVO> fillNames(List<WageRecordDO> records) {
        List<WageRecordVO> voList = wageRecordAssembler.toVOList(records);
        if (voList.isEmpty()) {
            return voList;
        }
        Map<Long, String> userNameMap = new HashMap<>();
        Set<Long> userIds = records.stream().map(WageRecordDO::getUserId)
                .filter(java.util.Objects::nonNull).collect(Collectors.toSet());
        if (!userIds.isEmpty()) {
            for (UserDO u : userMapper.selectBatchIds(userIds)) {
                userNameMap.put(u.getId(), u.getRealName() != null ? u.getRealName() : u.getUsername());
            }
        }
        Map<Long, String> orderNoMap = new HashMap<>();
        Set<Long> orderIds = records.stream().map(WageRecordDO::getOrderId)
                .filter(java.util.Objects::nonNull).collect(Collectors.toSet());
        if (!orderIds.isEmpty()) {
            for (ProductionOrderDO o : productionOrderMapper.selectBatchIds(orderIds)) {
                orderNoMap.put(o.getId(), o.getOrderNo());
            }
        }
        Map<Long, String> processNameMap = new HashMap<>();
        Set<Long> processIds = records.stream().map(WageRecordDO::getProcessId)
                .filter(java.util.Objects::nonNull).collect(Collectors.toSet());
        if (!processIds.isEmpty()) {
            for (ProcessDO p : processMapper.selectBatchIds(processIds)) {
                processNameMap.put(p.getId(), p.getProcessName());
            }
        }
        for (WageRecordVO vo : voList) {
            vo.setUserName(userNameMap.get(vo.getUserId()));
            vo.setOrderNo(orderNoMap.get(vo.getOrderId()));
            vo.setProcessName(processNameMap.get(vo.getProcessId()));
        }
        return voList;
    }
}
