package com.jinxu.mes.service;

import com.jinxu.mes.assembler.OrderReportAssembler;
import com.jinxu.mes.common.exception.BizException;
import com.jinxu.mes.dto.OrderReportCreateDTO;
import com.jinxu.mes.entity.OrderReportDO;
import com.jinxu.mes.entity.OrderTaskDO;
import com.jinxu.mes.entity.ProductionOrderDO;
import com.jinxu.mes.mapper.OrderReportMapper;
import com.jinxu.mes.mapper.OrderTaskMapper;
import com.jinxu.mes.mapper.ProductionOrderMapper;
import com.jinxu.mes.tenant.TenantContext;
import com.jinxu.mes.vo.OrderReportVO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 报工服务单元测试
 * 覆盖：参数校验、工单租户/状态校验、报工通过的原子累加（任务与工单均走条件 UPDATE）。
 */
@ExtendWith(MockitoExtension.class)
class OrderReportServiceTest {

    @Mock private OrderReportMapper reportMapper;
    @Mock private OrderTaskMapper orderTaskMapper;
    @Mock private ProductionOrderMapper orderMapper;
    @Mock private OrderReportAssembler reportAssembler;
    @Mock private WageRecordService wageRecordService;
    @Mock private FlowLogService flowLogService;
    @Mock private JdbcTemplate jdbcTemplate;

    @InjectMocks private OrderReportService orderReportService;

    @BeforeEach
    void setUp() {
        TenantContext.setTenantId(1L);
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    private OrderReportCreateDTO dto(Long orderId, BigDecimal finish, BigDecimal defect, Long taskId) {
        OrderReportCreateDTO d = new OrderReportCreateDTO();
        d.setOrderId(orderId);
        d.setFinishQty(finish);
        d.setDefectQty(defect);
        d.setTaskId(taskId);
        return d;
    }

    /** 构造加锁查询返回行（键名与 SQL 列名一致） */
    private static Map<String, Object> row(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            m.put((String) kv[i], kv[i + 1]);
        }
        return m;
    }

    /** 工单行（生产中、计划 10） */
    private static Map<String, Object> orderRow(String finished, String defect) {
        return row("plan_quantity", new BigDecimal("10"),
                "finished_qty", new BigDecimal(finished),
                "defect_qty", new BigDecimal(defect),
                "status", 2);
    }

    /** 派工任务行（进行中、计划 10） */
    private static Map<String, Object> taskRow(String finished) {
        return row("order_id", 10L,
                "plan_quantity", new BigDecimal("10"),
                "finished_qty", new BigDecimal(finished),
                "status", 2);
    }

    /** 按 SQL 内容区分工单行/派工任务行 */
    private void stubLockQuery(Map<String, Object> orderRow, Map<String, Object> taskRow) {
        when(jdbcTemplate.queryForList(anyString(), any(Object[].class))).thenAnswer(inv ->
                ((String) inv.getArgument(0)).contains("t_order_task")
                        ? List.of(taskRow)
                        : List.of(orderRow));
    }

    @Test
    @DisplayName("报工：工单ID为空抛参数异常")
    void create_orderIdRequired() {
        BizException ex = assertThrows(BizException.class,
                () -> orderReportService.create(dto(null, BigDecimal.ONE, null, null)));
        assertEquals("工单ID必填", ex.getMessage());
    }

    @Test
    @DisplayName("报工：合格数量为负抛参数异常")
    void create_qualifiedQtyInvalid() {
        BizException ex = assertThrows(BizException.class,
                () -> orderReportService.create(dto(10L, new BigDecimal("-1"), null, null)));
        assertEquals("合格数量不能为空且不小于 0", ex.getMessage());
    }

    @Test
    @DisplayName("报工：工单不存在抛业务异常")
    void create_orderNotFound() {
        when(orderMapper.selectById(10L)).thenReturn(null);
        BizException ex = assertThrows(BizException.class,
                () -> orderReportService.create(dto(10L, BigDecimal.ONE, null, null)));
        assertEquals("工单不存在", ex.getMessage());
    }

    @Test
    @DisplayName("报工：工单非生产中状态被拒绝")
    void create_orderStatusNotAllowed() {
        ProductionOrderDO order = new ProductionOrderDO();
        order.setId(10L);
        order.setTenantId(1L);
        when(orderMapper.selectById(10L)).thenReturn(order);
        // 状态 1=待开工，非生产中（2）
        stubLockQuery(row("plan_quantity", new BigDecimal("10"),
                "finished_qty", BigDecimal.ZERO, "defect_qty", BigDecimal.ZERO, "status", 1), null);

        BizException ex = assertThrows(BizException.class,
                () -> orderReportService.create(dto(10L, BigDecimal.ONE, null, null)));
        assertEquals("当前工单状态不允许报工", ex.getMessage());
    }

    @Test
    @DisplayName("报工：超过工单计划数量被拒绝")
    void create_qtyExceedPlan() {
        ProductionOrderDO order = new ProductionOrderDO();
        order.setId(10L);
        order.setTenantId(1L);
        when(orderMapper.selectById(10L)).thenReturn(order);
        // 计划 10、已完成 9，本次 3 → 超报
        stubLockQuery(orderRow("9", "0"), null);

        BizException ex = assertThrows(BizException.class,
                () -> orderReportService.create(dto(10L, new BigDecimal("3"), null, null)));
        assertEquals("报工数量超过工单计划数量", ex.getMessage());
    }

    @Test
    @DisplayName("报工成功：写入报工并原子累加派工任务与工单数量")
    void create_success_accumulates() {
        ProductionOrderDO order = new ProductionOrderDO();
        order.setId(10L);
        order.setTenantId(1L);
        order.setOrderNo("PO-001");
        when(orderMapper.selectById(10L)).thenReturn(order);

        stubLockQuery(orderRow("5", "1"), taskRow("4"));

        OrderTaskDO task = new OrderTaskDO();
        task.setId(20L);
        task.setTenantId(1L);
        task.setOrderId(10L);
        when(orderTaskMapper.selectById(20L)).thenReturn(task);

        when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(1);
        when(reportAssembler.toDO(any())).thenReturn(new OrderReportDO());
        when(reportAssembler.toVO(any())).thenReturn(new OrderReportVO());

        orderReportService.create(dto(10L, new BigDecimal("3"), new BigDecimal("2"), 20L));

        verify(reportMapper).insert(any(OrderReportDO.class));
        // 任务：完成任务本次 +3/+2；工单：已完成 +3、不良 +2
        verify(jdbcTemplate).update(argThat((String s) -> s.contains("t_order_task")),
                eq(new BigDecimal("3")), eq(new BigDecimal("2")), eq(20L), eq(2));
        verify(jdbcTemplate).update(argThat((String s) -> s.contains("t_production_order")),
                eq(new BigDecimal("3")), eq(new BigDecimal("2")), eq(10L), eq(2));
    }

    @Test
    @DisplayName("报工成功：无派工任务时只累加工单")
    void create_success_noTask() {
        ProductionOrderDO order = new ProductionOrderDO();
        order.setId(10L);
        order.setTenantId(1L);
        order.setOrderNo("PO-002");
        when(orderMapper.selectById(10L)).thenReturn(order);

        stubLockQuery(orderRow("0", "0"), null);

        when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(1);
        when(reportAssembler.toDO(any())).thenReturn(new OrderReportDO());
        when(reportAssembler.toVO(any())).thenReturn(new OrderReportVO());

        orderReportService.create(dto(10L, new BigDecimal("2"), null, null));

        verify(orderTaskMapper, never()).selectById(any());
        verify(jdbcTemplate, never()).update(argThat((String s) -> s.contains("t_order_task")), any(Object[].class));
        verify(jdbcTemplate).update(argThat((String s) -> s.contains("t_production_order")),
                eq(new BigDecimal("2")), eq(BigDecimal.ZERO), eq(10L), eq(2));
    }
}
