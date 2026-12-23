package com.jinxu.mes.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.jinxu.mes.common.exception.BizException;
import com.jinxu.mes.common.exception.NotFoundException;
import com.jinxu.mes.common.exception.ErrorMsg;
import com.jinxu.mes.entity.ProductDO;
import com.jinxu.mes.entity.ProductionOrderDO;
import com.jinxu.mes.entity.SalesOrderDO;
import com.jinxu.mes.entity.SalesOrderItemDO;
import com.jinxu.mes.enums.FlowActionEnum;
import com.jinxu.mes.enums.FlowBizTypeEnum;
import com.jinxu.mes.mapper.ProductMapper;
import com.jinxu.mes.mapper.ProductionOrderMapper;
import com.jinxu.mes.mapper.SalesOrderItemMapper;
import com.jinxu.mes.mapper.SalesOrderMapper;
import com.jinxu.mes.tenant.TenantContext;
import com.jinxu.mes.vo.ProductionOrderCreatedVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 销售订单 → 生产工单 生成服务
 * <p>按销售订单明细逐行生成工单，并按产品工艺路线展开派工任务；全过程同一事务。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SalesOrderProductionService {

    /** 资源名（统一文案用） */
    private static final String RESOURCE_SALES_ORDER = "销售订单";
    private static final String RESOURCE_PRODUCT = "产品";

    /** 允许生成工单的销售订单状态：2=已确认、3=生产中 */
    private static final int STATUS_CONFIRMED = 2;
    private static final int STATUS_PRODUCING = 3;
    /** 工单默认优先级（1最高 5最低） */
    private static final int DEFAULT_PRIORITY = 3;

    private final SalesOrderMapper salesOrderMapper;
    private final SalesOrderItemMapper salesOrderItemMapper;
    private final ProductMapper productMapper;
    private final ProductionOrderMapper productionOrderMapper;
    private final ProductionOrderService productionOrderService;
    private final OrderTaskExpansionService orderTaskExpansionService;
    private final FlowLogService flowLogService;

    /**
     * 销售订单一键生成生产工单。
     * <p>步骤：校验订单状态 → 逐行明细生成工单（product_id = item.material_id）→
     * 复用既有单号机制生成工单号 → 按产品工艺路线展开派工任务 → 订单状态置「生产中」。</p>
     *
     * @param salesOrderId 销售订单ID（按当前租户校验归属）
     * @param operatorId   操作人ID（写入工单 created_by）
     * @return 每行明细对应一张工单的生成结果（含工单号与派工任务数）
     */
    @Transactional
    public List<ProductionOrderCreatedVO> generateProductionOrders(Long salesOrderId, Long operatorId) {
        Long tenantId = TenantContext.getTenantId();

        // 1. 加载并校验销售订单归属与状态
        SalesOrderDO salesOrder = salesOrderMapper.selectById(salesOrderId);
        if (salesOrder == null || !tenantId.equals(salesOrder.getTenantId())) {
            throw new NotFoundException(ErrorMsg.basicNotFound(RESOURCE_SALES_ORDER));
        }
        Integer status = salesOrder.getStatus();
        if (status == null || (status != STATUS_CONFIRMED && status != STATUS_PRODUCING)) {
            throw new BizException(ErrorMsg.SALES_ORDER_STATUS_NOT_ALLOWED);
        }

        // 2. 加载订单明细
        List<SalesOrderItemDO> items = salesOrderItemMapper.selectList(new QueryWrapper<SalesOrderItemDO>()
                .eq("order_id", salesOrderId)
                .orderByAsc("id"));

        // 3. 逐行生成工单并展开派工任务
        List<ProductionOrderCreatedVO> result = new ArrayList<>();
        for (SalesOrderItemDO item : items) {
            // 演示约定：t_sales_order_item 无 product_id，按 material_id 一一映射到产品
            Long productId = item.getMaterialId();
            ProductDO product = productId == null ? null : productMapper.selectById(productId);
            if (product == null || !tenantId.equals(product.getTenantId())) {
                throw new NotFoundException(ErrorMsg.basicNotFound(RESOURCE_PRODUCT));
            }

            ProductionOrderDO order = buildOrder(salesOrder, product, item, operatorId, tenantId);
            productionOrderMapper.insert(order);

            // 单据操作日志：系统自动生成的生产工单，操作人记为「系统」
            flowLogService.recordSystemStatus(FlowBizTypeEnum.PRODUCTION_ORDER, order.getId(), order.getOrderNo(),
                    FlowActionEnum.GENERATE_ORDER, null, order.getStatus(),
                    "由销售订单 " + salesOrder.getOrderNo() + " 自动生成");

            // 按产品工艺路线展开派工任务（无路线则 0 条，不报错）
            int taskCount = orderTaskExpansionService.expandTasks(order);

            ProductionOrderCreatedVO vo = new ProductionOrderCreatedVO();
            vo.setOrderId(order.getId());
            vo.setOrderNo(order.getOrderNo());
            vo.setProductId(order.getProductId());
            vo.setProductName(order.getProductNameSnapshot());
            vo.setPlanQuantity(order.getPlanQuantity());
            vo.setTaskCount(taskCount);
            result.add(vo);
        }

        // 4. 销售订单状态置为「生产中」
        SalesOrderDO update = new SalesOrderDO();
        update.setId(salesOrder.getId());
        update.setStatus(STATUS_PRODUCING);
        salesOrderMapper.updateById(update);

        // 单据操作日志：销售订单一键生成工单，状态置为「生产中」，与业务同事务
        flowLogService.recordStatus(FlowBizTypeEnum.SALES_ORDER, salesOrder.getId(), salesOrder.getOrderNo(),
                FlowActionEnum.GENERATE_ORDER, status, STATUS_PRODUCING,
                "一键生成生产工单，共 " + result.size() + " 张");

        log.info("销售订单生成工单: salesOrderNo={}, 工单数={}", salesOrder.getOrderNo(), result.size());
        return result;
    }

    /**
     * 依据销售订单 + 产品 + 明细行构建工单实体。
     */
    private ProductionOrderDO buildOrder(SalesOrderDO salesOrder, ProductDO product,
                                         SalesOrderItemDO item, Long operatorId, Long tenantId) {
        ProductionOrderDO order = new ProductionOrderDO();
        order.setTenantId(tenantId);
        order.setOrderNo(productionOrderService.generateOrderNo(tenantId));
        order.setProductId(product.getId());
        order.setProductNameSnapshot(product.getProductName());
        order.setPlanQuantity(item.getQuantity());
        order.setFinishedQty(BigDecimal.ZERO);
        order.setDefectQty(BigDecimal.ZERO);
        order.setPlanStartDate(salesOrder.getOrderDate());
        order.setPlanEndDate(salesOrder.getDeliveryDate());
        order.setSalesOrderId(salesOrder.getId());
        order.setPriority(DEFAULT_PRIORITY);
        order.setStatus(1);
        order.setCreatedBy(operatorId);
        return order;
    }
}
