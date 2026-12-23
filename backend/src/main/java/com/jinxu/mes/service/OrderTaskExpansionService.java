package com.jinxu.mes.service;

import com.jinxu.mes.entity.OrderTaskDO;
import com.jinxu.mes.entity.ProcessRouteItemDO;
import com.jinxu.mes.entity.ProductionOrderDO;
import com.jinxu.mes.enums.FlowActionEnum;
import com.jinxu.mes.enums.FlowBizTypeEnum;
import com.jinxu.mes.mapper.OrderTaskMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

/**
 * 工单派工任务展开组件
 * <p>统一「按产品工艺路线为工单展开派工任务」的逻辑，供手工新建工单与销售订单一键生成工单复用，
 * 避免两处复制粘贴导致行为不一致。</p>
 */
@Service
@RequiredArgsConstructor
public class OrderTaskExpansionService {

    private final ProcessRouteService processRouteService;
    private final OrderTaskMapper orderTaskMapper;
    private final FlowLogService flowLogService;

    /**
     * 按产品工艺路线为指定工单展开派工任务。
     * <p>逐条按 seq_no 顺序写入 t_order_task：order_id、process_id、process_name_snapshot、
     * route_seq_no = 路线 seq_no、plan_quantity = 工单计划数量、status = 1(待接收)。
     * 产品无工艺路线时不建任务也不报错。</p>
     *
     * @param order 已保存的工单（须含 id 与 productId）
     * @return 新建派工任务条数（无路线时为 0）
     */
    public int expandTasks(ProductionOrderDO order) {
        List<ProcessRouteItemDO> routeItems = processRouteService.listRouteItemsByProduct(order.getProductId());
        int count = 0;
        for (ProcessRouteItemDO item : routeItems) {
            OrderTaskDO task = new OrderTaskDO();
            task.setOrderId(order.getId());
            task.setProcessId(item.getProcessId());
            task.setProcessNameSnapshot(item.getProcessNameSnapshot());
            task.setRouteSeqNo(item.getSeqNo());
            task.setPlanQuantity(order.getPlanQuantity());
            task.setFinishedQty(BigDecimal.ZERO);
            task.setDefectQty(BigDecimal.ZERO);
            task.setStatus(1);
            orderTaskMapper.insert(task);
            // 系统自动派工：按工艺路线展开任务，逐条留痕（操作人记为「系统」）
            flowLogService.recordSystemAction(FlowBizTypeEnum.ORDER_TASK, task.getId(), null,
                    FlowActionEnum.DISPATCH, "按工艺路线自动展开派工任务：工序=" + task.getProcessNameSnapshot());
            count++;
        }
        return count;
    }
}
