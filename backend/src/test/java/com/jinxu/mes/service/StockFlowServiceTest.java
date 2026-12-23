package com.jinxu.mes.service;

import com.jinxu.mes.assembler.StockFlowAssembler;
import com.jinxu.mes.tenant.TenantContext;
import com.jinxu.mes.vo.ReconcileVO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

/**
 * 库存流水服务单元测试
 * 覆盖 R4 红线：stock_qty 与 flow_sum 对平（diff / balanced）
 */
@ExtendWith(MockitoExtension.class)
class StockFlowServiceTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    private StockFlowService stockFlowService;

    @BeforeEach
    void setUp() {
        TenantContext.setTenantId(1L);
        stockFlowService = new StockFlowService(jdbcTemplate, new StockFlowAssembler());
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @SuppressWarnings("unchecked")
    private void stub(BigDecimal stockQty, BigDecimal flowSum) {
        when(jdbcTemplate.queryForObject(anyString(), eq(BigDecimal.class), any(Object[].class)))
                .thenReturn(stockQty)
                .thenReturn(flowSum);
    }

    @Test
    @DisplayName("对平：库存与流水相等时 balanced=true 且 diff=0")
    void reconcile_balanced() {
        stub(new BigDecimal("100"), new BigDecimal("100"));
        ReconcileVO vo = stockFlowService.reconcile(5L, 1L);
        assertEquals(0, new BigDecimal("100").compareTo(vo.getStockQty()));
        assertEquals(0, new BigDecimal("100").compareTo(vo.getFlowSum()));
        assertEquals(0, BigDecimal.ZERO.compareTo(vo.getDiff()));
        assertTrue(vo.getBalanced());
        assertEquals(5L, vo.getMaterialId());
        assertEquals(1L, vo.getWarehouseId());
    }

    @Test
    @DisplayName("对平：库存大于流水时 diff 为正且 balanced=false")
    void reconcile_unbalanced() {
        stub(new BigDecimal("100"), new BigDecimal("90"));
        ReconcileVO vo = stockFlowService.reconcile(null, null);
        assertEquals(0, new BigDecimal("10").compareTo(vo.getDiff()));
        assertFalse(vo.getBalanced());
    }

    @Test
    @DisplayName("对平：NULL 归零处理")
    void reconcile_nullSafe() {
        stub(null, null);
        ReconcileVO vo = stockFlowService.reconcile(1L, null);
        assertEquals(0, BigDecimal.ZERO.compareTo(vo.getStockQty()));
        assertEquals(0, BigDecimal.ZERO.compareTo(vo.getFlowSum()));
        assertTrue(vo.getBalanced());
    }
}
