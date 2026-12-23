package com.jinxu.mes.service;

import com.jinxu.mes.common.exception.BizException;
import com.jinxu.mes.entity.ProductDO;
import com.jinxu.mes.entity.ProductionOrderDO;
import com.jinxu.mes.entity.SalesOrderDO;
import com.jinxu.mes.entity.SalesOrderItemDO;
import com.jinxu.mes.mapper.ProductMapper;
import com.jinxu.mes.mapper.ProductionOrderMapper;
import com.jinxu.mes.mapper.SalesOrderItemMapper;
import com.jinxu.mes.mapper.SalesOrderMapper;
import com.jinxu.mes.tenant.TenantContext;
import com.jinxu.mes.vo.ProductionOrderCreatedVO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 销售订单 → 生产工单 生成服务单元测试（Mockito，不依赖 Spring / DB）
 * 覆盖：生成成功（任务数 = 路线条数）、状态不合法、销售订单不存在。
 */
@ExtendWith(MockitoExtension.class)
class SalesOrderProductionServiceTest {

    @Mock private SalesOrderMapper salesOrderMapper;
    @Mock private SalesOrderItemMapper salesOrderItemMapper;
    @Mock private ProductMapper productMapper;
    @Mock private ProductionOrderMapper productionOrderMapper;
    @Mock private ProductionOrderService productionOrderService;
    @Mock private OrderTaskExpansionService orderTaskExpansionService;
    @Mock private FlowLogService flowLogService;

    @InjectMocks private SalesOrderProductionService salesOrderProductionService;

    @BeforeEach
    void setUp() {
        TenantContext.setTenantId(1L);
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    private SalesOrderDO confirmedOrder() {
        SalesOrderDO order = new SalesOrderDO();
        order.setId(1L);
        order.setTenantId(1L);
        order.setOrderNo("SO-20261110-001");
        order.setOrderDate(LocalDate.of(2026, 11, 10));
        order.setDeliveryDate(LocalDate.of(2026, 11, 20));
        order.setStatus(2);
        return order;
    }

    private SalesOrderItemDO item() {
        SalesOrderItemDO item = new SalesOrderItemDO();
        item.setId(11L);
        item.setOrderId(1L);
        item.setMaterialId(1L);
        item.setQuantity(new BigDecimal("50"));
        item.setUnitPrice(new BigDecimal("500"));
        return item;
    }

    @Test
    @DisplayName("生成工单：按路线展开任务，任务数 = 路线条数，订单状态置生产中")
    void generate_ok_taskCountEqualsRouteSize() {
        when(salesOrderMapper.selectById(1L)).thenReturn(confirmedOrder());
        when(salesOrderItemMapper.selectList(any())).thenReturn(List.of(item()));

        ProductDO product = new ProductDO();
        product.setId(1L);
        product.setTenantId(1L);
        product.setProductName("钣金外壳A型");
        when(productMapper.selectById(1L)).thenReturn(product);

        when(productionOrderService.generateOrderNo(1L)).thenReturn("MO-20261113-001");
        // 路线 5 条 → 派工任务 5 条
        when(orderTaskExpansionService.expandTasks(any())).thenReturn(5);

        List<ProductionOrderCreatedVO> result = salesOrderProductionService.generateProductionOrders(1L, 99L);

        assertEquals(1, result.size());
        assertEquals("MO-20261113-001", result.get(0).getOrderNo());
        assertEquals(5, result.get(0).getTaskCount());
        verify(productionOrderMapper).insert(any(ProductionOrderDO.class));
        verify(orderTaskExpansionService).expandTasks(any(ProductionOrderDO.class));
        verify(salesOrderMapper).updateById(any(SalesOrderDO.class));
    }

    @Test
    @DisplayName("生成工单：订单状态非已确认/生产中抛业务异常")
    void generate_statusNotAllowed() {
        SalesOrderDO draft = confirmedOrder();
        draft.setStatus(1);
        when(salesOrderMapper.selectById(1L)).thenReturn(draft);

        BizException ex = assertThrows(BizException.class,
                () -> salesOrderProductionService.generateProductionOrders(1L, 99L));
        assertEquals("当前单据状态不允许生成工单", ex.getMessage());
        verify(productionOrderMapper, never()).insert(any(ProductionOrderDO.class));
    }

    @Test
    @DisplayName("生成工单：销售订单不存在抛业务异常")
    void generate_orderNotFound() {
        when(salesOrderMapper.selectById(9L)).thenReturn(null);

        BizException ex = assertThrows(BizException.class,
                () -> salesOrderProductionService.generateProductionOrders(9L, 99L));
        assertEquals("销售订单不存在", ex.getMessage());
    }
}
