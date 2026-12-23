package com.jinxu.mes.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jinxu.mes.assembler.BasicAssembler;
import com.jinxu.mes.common.exception.BizException;
import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.dto.CustomerSaveDTO;
import com.jinxu.mes.dto.ProcessSaveDTO;
import com.jinxu.mes.dto.WarehouseSaveDTO;
import com.jinxu.mes.entity.CustomerDO;
import com.jinxu.mes.entity.ProcessDO;
import com.jinxu.mes.entity.ProductDO;
import com.jinxu.mes.entity.SupplierDO;
import com.jinxu.mes.entity.WarehouseDO;
import com.jinxu.mes.mapper.CustomerMapper;
import com.jinxu.mes.mapper.OrderTaskMapper;
import com.jinxu.mes.mapper.OutsourcingIssueMapper;
import com.jinxu.mes.mapper.ProcessMapper;
import com.jinxu.mes.mapper.ProductMapper;
import com.jinxu.mes.mapper.ProductionOrderMapper;
import com.jinxu.mes.mapper.SalesOrderMapper;
import com.jinxu.mes.mapper.StockMapper;
import com.jinxu.mes.mapper.SupplierMapper;
import com.jinxu.mes.mapper.WarehouseMapper;
import com.jinxu.mes.tenant.TenantContext;
import com.jinxu.mes.vo.CustomerVO;
import com.jinxu.mes.vo.WarehouseVO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 基础资料 CRUD 服务单元测试（Mockito，不依赖 Spring / DB）
 * 覆盖：编码重复、跨租户隔离、被引用不可删除、删除成功、新增租户注入、分页
 */
@ExtendWith(MockitoExtension.class)
class BasicCrudServiceTest {

    @Mock private WarehouseMapper warehouseMapper;
    @Mock private StockMapper stockMapper;
    @Mock private SupplierMapper supplierMapper;
    @Mock private OutsourcingIssueMapper outsourcingIssueMapper;
    @Mock private ProcessMapper processMapper;
    @Mock private OrderTaskMapper orderTaskMapper;
    @Mock private ProductMapper productMapper;
    @Mock private ProductionOrderMapper productionOrderMapper;
    @Mock private CustomerMapper customerMapper;
    @Mock private SalesOrderMapper salesOrderMapper;
    @Mock private BasicAssembler basicAssembler;

    @InjectMocks private WarehouseService warehouseService;
    @InjectMocks private SupplierService supplierService;
    @InjectMocks private ProcessService processService;
    @InjectMocks private ProductService productService;
    @InjectMocks private CustomerService customerService;

    @BeforeEach
    void setUp() {
        TenantContext.setTenantId(1L);
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    /* ==================== 仓库 ==================== */

    @Test
    @DisplayName("仓库分页：返回记录与总数")
    void warehouse_page_ok() {
        WarehouseDO d = new WarehouseDO();
        d.setId(1L);
        d.setTenantId(1L);
        Page<WarehouseDO> p = new Page<>(1, 20);
        p.setRecords(List.of(d));
        p.setTotal(1L);
        when(warehouseMapper.selectPage(any(), any())).thenReturn(p);
        when(basicAssembler.toWarehouseVOList(any())).thenReturn(List.of(new WarehouseVO()));

        PageResult<WarehouseVO> result = warehouseService.page(1, 20, "主");

        assertEquals(1L, result.getTotal());
        assertEquals(1, result.getRecords().size());
    }

    @Test
    @DisplayName("仓库新增：编码重复抛业务异常")
    void warehouse_save_duplicateCode() {
        WarehouseSaveDTO dto = new WarehouseSaveDTO();
        dto.setWarehouseCode("W-DUP");
        WarehouseDO entity = new WarehouseDO();
        entity.setWarehouseCode("W-DUP");
        when(basicAssembler.toWarehouseDO(dto)).thenReturn(entity);
        when(warehouseMapper.selectCount(any())).thenReturn(1L);

        BizException ex = assertThrows(BizException.class, () -> warehouseService.save(dto));
        assertTrue(ex.getMessage().contains("仓库编码已存在"));
    }

    @Test
    @DisplayName("仓库新增：tenantId 被正确注入并落库")
    void warehouse_save_setsTenantId() {
        WarehouseSaveDTO dto = new WarehouseSaveDTO();
        dto.setWarehouseCode("W-1");
        WarehouseDO entity = new WarehouseDO();
        entity.setWarehouseCode("W-1");
        when(basicAssembler.toWarehouseDO(dto)).thenReturn(entity);
        when(warehouseMapper.selectCount(any())).thenReturn(0L);
        when(basicAssembler.toWarehouseVO(any())).thenReturn(new WarehouseVO());

        warehouseService.save(dto);

        assertEquals(1L, entity.getTenantId().longValue());
        verify(warehouseMapper).insert(entity);
    }

    @Test
    @DisplayName("仓库删除：被库存引用时抛业务异常")
    void warehouse_delete_inUse() {
        WarehouseDO current = new WarehouseDO();
        current.setId(1L);
        current.setTenantId(1L);
        when(warehouseMapper.selectById(1L)).thenReturn(current);
        when(stockMapper.selectCount(any())).thenReturn(3L);

        BizException ex = assertThrows(BizException.class, () -> warehouseService.delete(1L));
        assertTrue(ex.getMessage().contains("已被业务单据引用"));
        verify(warehouseMapper, never()).deleteById(any());
    }

    @Test
    @DisplayName("仓库删除：无引用时逻辑删除成功")
    void warehouse_delete_ok() {
        WarehouseDO current = new WarehouseDO();
        current.setId(1L);
        current.setTenantId(1L);
        when(warehouseMapper.selectById(1L)).thenReturn(current);
        when(stockMapper.selectCount(any())).thenReturn(0L);

        warehouseService.delete(1L);

        verify(warehouseMapper).deleteById(1L);
    }

    @Test
    @DisplayName("仓库删除：跨租户访问抛业务异常且不删除")
    void warehouse_delete_tenantMismatch() {
        WarehouseDO other = new WarehouseDO();
        other.setId(9L);
        other.setTenantId(2L);
        when(warehouseMapper.selectById(9L)).thenReturn(other);

        BizException ex = assertThrows(BizException.class, () -> warehouseService.delete(9L));
        assertEquals("仓库不存在", ex.getMessage());
        verify(warehouseMapper, never()).deleteById(any());
    }

    /* ==================== 供应商 ==================== */

    @Test
    @DisplayName("供应商详情：跨租户访问抛业务异常")
    void supplier_getById_tenantMismatch() {
        SupplierDO d = new SupplierDO();
        d.setId(1L);
        d.setTenantId(2L);
        when(supplierMapper.selectById(1L)).thenReturn(d);

        BizException ex = assertThrows(BizException.class, () -> supplierService.getById(1L));
        assertEquals("供应商不存在", ex.getMessage());
    }

    @Test
    @DisplayName("供应商删除：无引用时逻辑删除成功")
    void supplier_delete_ok() {
        SupplierDO current = new SupplierDO();
        current.setId(5L);
        current.setTenantId(1L);
        when(supplierMapper.selectById(5L)).thenReturn(current);
        when(outsourcingIssueMapper.selectCount(any())).thenReturn(0L);

        supplierService.delete(5L);

        verify(supplierMapper).deleteById(5L);
    }

    /* ==================== 工序、产品 ==================== */

    @Test
    @DisplayName("工序新增：编码重复抛业务异常")
    void process_save_duplicateCode() {
        ProcessSaveDTO dto = new ProcessSaveDTO();
        dto.setProcessCode("P-DUP");
        ProcessDO entity = new ProcessDO();
        entity.setProcessCode("P-DUP");
        when(basicAssembler.toProcessDO(dto)).thenReturn(entity);
        when(processMapper.selectCount(any())).thenReturn(1L);

        BizException ex = assertThrows(BizException.class, () -> processService.save(dto));
        assertTrue(ex.getMessage().contains("工序编码已存在"));
    }

    @Test
    @DisplayName("产品删除：被生产工单引用时抛业务异常")
    void product_delete_inUse() {
        ProductDO current = new ProductDO();
        current.setId(3L);
        current.setTenantId(1L);
        when(productMapper.selectById(3L)).thenReturn(current);
        when(productionOrderMapper.selectCount(any())).thenReturn(2L);

        BizException ex = assertThrows(BizException.class, () -> productService.delete(3L));
        assertTrue(ex.getMessage().contains("产品"));
        verify(productMapper, never()).deleteById(any());
    }

    /* ==================== 客户 ==================== */

    @Test
    @DisplayName("客户新增：tenantId 被正确注入并落库")
    void customer_save_setsTenantId() {
        CustomerSaveDTO dto = new CustomerSaveDTO();
        dto.setCustomerCode("C-1");
        CustomerDO entity = new CustomerDO();
        entity.setCustomerCode("C-1");
        when(basicAssembler.toCustomerDO(dto)).thenReturn(entity);
        when(customerMapper.selectCount(any())).thenReturn(0L);
        when(basicAssembler.toCustomerVO(any())).thenReturn(new CustomerVO());

        customerService.save(dto);

        assertEquals(1L, entity.getTenantId().longValue());
        verify(customerMapper).insert(entity);
    }

    @Test
    @DisplayName("客户删除：被销售订单引用时抛业务异常")
    void customer_delete_inUse() {
        CustomerDO current = new CustomerDO();
        current.setId(3L);
        current.setTenantId(1L);
        when(customerMapper.selectById(3L)).thenReturn(current);
        when(salesOrderMapper.selectCount(any())).thenReturn(1L);

        BizException ex = assertThrows(BizException.class, () -> customerService.delete(3L));
        assertTrue(ex.getMessage().contains("客户"));
        verify(customerMapper, never()).deleteById(any());
    }

    @Test
    @DisplayName("客户详情：查不到抛业务异常")
    void customer_getById_notFound() {
        when(customerMapper.selectById(9L)).thenReturn(null);

        BizException ex = assertThrows(BizException.class, () -> customerService.getById(9L));
        assertEquals("客户不存在", ex.getMessage());
    }
}
