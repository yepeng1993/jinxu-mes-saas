package com.jinxu.mes.service;

import cn.dev33.satoken.stp.StpUtil;
import com.jinxu.mes.common.exception.BizException;
import com.jinxu.mes.common.exception.ErrorMsg;
import com.jinxu.mes.config.InterlockProperties;
import com.jinxu.mes.dto.PdaReportDTO;
import com.jinxu.mes.entity.MaterialDO;
import com.jinxu.mes.entity.OrderTaskDO;
import com.jinxu.mes.entity.ProductionOrderDO;
import com.jinxu.mes.entity.UserDO;
import com.jinxu.mes.entity.WarehouseDO;
import com.jinxu.mes.mapper.MaterialMapper;
import com.jinxu.mes.mapper.OrderTaskMapper;
import com.jinxu.mes.mapper.ProductionOrderMapper;
import com.jinxu.mes.mapper.UserMapper;
import com.jinxu.mes.mapper.WarehouseMapper;
import com.jinxu.mes.tenant.TenantContext;
import com.jinxu.mes.vo.PdaResolveVO;
import com.jinxu.mes.vo.PdaTaskVO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/**
 * PDA 扫码服务单元测试
 * 覆盖：条码前缀解析（PO/MT/LOC/WH）、无前缀顺序匹配、无法识别、任务归属校验、报工数量非法
 */
@ExtendWith(MockitoExtension.class)
class PdaServiceTest {

    /** 联锁用例的登录用户ID：派工任务的归属人必须是当前登录人，否则会被归属校验提前拦截 */
    private static final Long LOGIN_USER_ID = 7L;

    @Mock private OrderReportService orderReportService;
    @Mock private StockInService stockInService;
    @Mock private StockOutService stockOutService;
    @Mock private ProductionOrderMapper orderMapper;
    @Mock private OrderTaskMapper orderTaskMapper;
    @Mock private MaterialMapper materialMapper;
    @Mock private UserMapper userMapper;
    @Mock private WarehouseMapper warehouseMapper;
    @Mock private JdbcTemplate jdbcTemplate;
    @Mock private InterlockProperties interlockProperties;
    @Mock private FlowLogService flowLogService;

    @InjectMocks private PdaService pdaService;

    @BeforeEach
    void setUp() {
        TenantContext.setTenantId(1L);
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    private ProductionOrderDO order(Long id, String orderNo) {
        ProductionOrderDO o = new ProductionOrderDO();
        o.setId(id);
        o.setTenantId(1L);
        o.setOrderNo(orderNo);
        o.setProductNameSnapshot("测试产品");
        return o;
    }

    @Test
    @DisplayName("解析：PO 前缀命中工单")
    void resolve_poPrefix() {
        when(orderMapper.selectOne(any())).thenReturn(order(10L, "MO-001"));

        PdaResolveVO vo = pdaService.resolve("PO:MO-001");

        assertEquals("ORDER", vo.getCodeType());
        assertEquals(10L, vo.getBizId().longValue());
        assertEquals("MO-001", vo.getBizNo());
    }

    @Test
    @DisplayName("解析：MT 前缀命中物料")
    void resolve_mtPrefix() {
        MaterialDO material = new MaterialDO();
        material.setId(20L);
        material.setTenantId(1L);
        material.setMaterialCode("MT-001");
        material.setMaterialName("冷轧板");
        when(materialMapper.selectOne(any())).thenReturn(material);

        PdaResolveVO vo = pdaService.resolve("MT:MT-001");

        assertEquals("MATERIAL", vo.getCodeType());
        assertEquals(20L, vo.getBizId().longValue());
        assertEquals("MT-001", vo.getBizNo());
    }

    @Test
    @DisplayName("解析：LOC 前缀命中库位")
    void resolve_locPrefix() {
        Map<String, Object> row = new HashMap<>();
        row.put("id", 100L);
        row.put("loc_code", "A1");
        row.put("loc_name", "A1库位");
        row.put("warehouse_id", 9L);
        when(jdbcTemplate.queryForList(anyString(), eq(1L), eq("A1"))).thenReturn(List.of(row));

        PdaResolveVO vo = pdaService.resolve("LOC:A1");

        assertEquals("LOCATION", vo.getCodeType());
        assertEquals(100L, vo.getBizId().longValue());
        assertEquals("A1", vo.getBizNo());
    }

    @Test
    @DisplayName("解析：WH 前缀命中仓库")
    void resolve_whPrefix() {
        WarehouseDO warehouse = new WarehouseDO();
        warehouse.setId(30L);
        warehouse.setTenantId(1L);
        warehouse.setWarehouseCode("WH-001");
        warehouse.setWarehouseName("原料仓");
        when(warehouseMapper.selectOne(any())).thenReturn(warehouse);

        PdaResolveVO vo = pdaService.resolve("WH:WH-001");

        assertEquals("WAREHOUSE", vo.getCodeType());
        assertEquals(30L, vo.getBizId().longValue());
        assertEquals("WH-001", vo.getBizNo());
    }

    @Test
    @DisplayName("解析：无前缀按 PO→MT→LOC→WH 顺序命中工单")
    void resolve_noPrefix_orderFirst() {
        when(orderMapper.selectOne(any())).thenReturn(order(10L, "MO-002"));

        PdaResolveVO vo = pdaService.resolve("MO-002");

        assertEquals("ORDER", vo.getCodeType());
        assertEquals(10L, vo.getBizId().longValue());
    }

    @Test
    @DisplayName("解析：全部匹配不到抛无法识别异常")
    void resolve_unrecognized() {
        when(orderMapper.selectOne(any())).thenReturn(null);
        when(materialMapper.selectOne(any())).thenReturn(null);
        when(jdbcTemplate.queryForList(anyString(), eq(1L), eq("NOPE"))).thenReturn(List.of());
        when(warehouseMapper.selectOne(any())).thenReturn(null);

        BizException ex = assertThrows(BizException.class, () -> pdaService.resolve("NOPE"));

        assertEquals(ErrorMsg.pdaCodeUnrecognized("NOPE"), ex.getMessage());
    }

    @Test
    @DisplayName("开工：任务不属于当前用户抛异常")
    void startTask_notMine() {
        OrderTaskDO task = new OrderTaskDO();
        task.setId(5L);
        task.setTenantId(1L);
        task.setAssigneeId(99L);
        task.setStatus(1);
        when(orderTaskMapper.selectById(5L)).thenReturn(task);

        BizException ex = assertThrows(BizException.class,
                () -> pdaService.startTask(5L, false, null));

        assertEquals(ErrorMsg.PDA_TASK_NOT_MINE, ex.getMessage());
    }

    /**
     * 构造派工任务，用于联锁用例。
     * <p>归属人固定为 {@link #LOGIN_USER_ID}，与 {@link #asUser(Long)} 的登录上下文搭配，
     * 保证用例能通过「任务归属」校验、走到待测的联锁逻辑。</p>
     *
     * @param id     任务ID
     * @param status 状态（1=待接收 2=进行中 4=完成）
     * @param seqNo  工序序号
     * @return 派工任务
     */
    private OrderTaskDO navTask(Long id, Integer status, Integer seqNo) {
        OrderTaskDO task = new OrderTaskDO();
        task.setId(id);
        task.setTenantId(1L);
        task.setOrderId(100L);
        task.setStatus(status);
        task.setRouteSeqNo(seqNo);
        task.setProcessNameSnapshot("折弯");
        task.setAssigneeId(LOGIN_USER_ID);
        return task;
    }

    /**
     * 模拟指定用户已登录。
     * <p>{@code PdaService#currentUserId()} 走 Sa-Token 静态方法取当前登录人，单元测试无 Sa-Token 上下文，
     * 需静态 mock 才能构造「本人任务」场景。</p>
     *
     * @param userId 登录用户ID
     * @return 静态 mock 句柄，须用 try-with-resources 包裹，避免污染其他用例
     */
    private MockedStatic<StpUtil> asUser(Long userId) {
        MockedStatic<StpUtil> stpUtil = mockStatic(StpUtil.class);
        stpUtil.when(StpUtil::getLoginIdAsLong).thenReturn(userId);
        return stpUtil;
    }

    @Test
    @DisplayName("联锁：前道工序未完工时开工被拦截")
    void startTask_prevProcessNotDone_blocked() {
        when(orderTaskMapper.selectById(5L)).thenReturn(navTask(5L, 1, 3));
        when(interlockProperties.isEnabled()).thenReturn(true);

        OrderTaskDO prev = navTask(4L, 2, 1);
        prev.setProcessNameSnapshot("激光切割");
        when(orderTaskMapper.selectOne(any())).thenReturn(prev);

        BizException ex;
        try (MockedStatic<StpUtil> ignored = asUser(LOGIN_USER_ID)) {
            ex = assertThrows(BizException.class, () -> pdaService.startTask(5L, false, null));
        }

        assertEquals(ErrorMsg.interlockPrevProcessUndone("激光切割", 1), ex.getMessage());
    }

    @Test
    @DisplayName("联锁：强制开工未填写原因抛异常")
    void startTask_forceWithoutReason() {
        when(orderTaskMapper.selectById(5L)).thenReturn(navTask(5L, 1, 3));
        when(interlockProperties.isEnabled()).thenReturn(true);
        when(orderTaskMapper.selectOne(any())).thenReturn(navTask(4L, 2, 1));

        BizException ex;
        try (MockedStatic<StpUtil> ignored = asUser(LOGIN_USER_ID)) {
            ex = assertThrows(BizException.class, () -> pdaService.startTask(5L, true, "  "));
        }

        assertEquals(ErrorMsg.INTERLOCK_FORCE_REASON_REQUIRED, ex.getMessage());
    }

    @Test
    @DisplayName("联锁：无强制开工权限时抛异常")
    void startTask_forceNotPermitted() {
        when(orderTaskMapper.selectById(5L)).thenReturn(navTask(5L, 1, 3));
        when(interlockProperties.isEnabled()).thenReturn(true);
        when(orderTaskMapper.selectOne(any())).thenReturn(navTask(4L, 2, 1));

        // 当前登录人角色为「工人」，不在强制开工白名单（ADMIN/BOSS）内
        UserDO operator = new UserDO();
        operator.setId(LOGIN_USER_ID);
        operator.setRoleType("WORKER");
        when(userMapper.selectById(LOGIN_USER_ID)).thenReturn(operator);
        when(interlockProperties.getForceStartRoles()).thenReturn(List.of("ADMIN", "BOSS"));

        BizException ex;
        try (MockedStatic<StpUtil> ignored = asUser(LOGIN_USER_ID)) {
            ex = assertThrows(BizException.class, () -> pdaService.startTask(5L, true, "客户急件"));
        }

        assertEquals(ErrorMsg.INTERLOCK_FORCE_NOT_PERMITTED, ex.getMessage());
    }

    @Test
    @DisplayName("联锁：未维护工艺路线（无工序序号）的任务不参与联锁")
    void startTask_noRouteSeqNotBlocked() {
        OrderTaskDO task = navTask(5L, 1, null);
        when(orderTaskMapper.selectById(5L)).thenReturn(task);

        PdaTaskVO vo;
        try (MockedStatic<StpUtil> ignored = asUser(LOGIN_USER_ID)) {
            vo = pdaService.startTask(5L, false, null);
        }

        assertEquals(2, vo.getStatus().intValue());
    }

    @Test
    @DisplayName("扫码报工：合格数量为负抛异常")
    void report_qualifiedQtyInvalid() {
        when(orderMapper.selectOne(any())).thenReturn(order(10L, "MO-001"));

        PdaReportDTO dto = new PdaReportDTO();
        dto.setCode("PO:MO-001");
        dto.setFinishQty(new BigDecimal("-1"));

        BizException ex = assertThrows(BizException.class, () -> pdaService.report(dto));

        assertEquals(ErrorMsg.QUALIFIED_QTY_INVALID, ex.getMessage());
    }
}
