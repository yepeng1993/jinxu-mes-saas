package com.jinxu.mes.assembler;

import com.jinxu.mes.dto.ProductionOrderSaveDTO;
import com.jinxu.mes.entity.OrderTaskDO;
import com.jinxu.mes.entity.ProductionOrderDO;
import com.jinxu.mes.vo.OrderTaskVO;
import com.jinxu.mes.vo.ProductionOrderVO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 工单 / 派工任务 DO / DTO / VO 转换器
 */
@Component
public class ProductionOrderAssembler {

    /** 工单 DO → VO */
    public ProductionOrderVO toVO(ProductionOrderDO d) {
        if (d == null) {
            return null;
        }
        ProductionOrderVO v = new ProductionOrderVO();
        v.setId(d.getId());
        v.setTenantId(d.getTenantId());
        v.setCreatedAt(d.getCreatedAt());
        v.setUpdatedAt(d.getUpdatedAt());
        v.setIsDeleted(d.getIsDeleted());
        v.setOrderNo(d.getOrderNo());
        v.setProductId(d.getProductId());
        v.setProductNameSnapshot(d.getProductNameSnapshot());
        v.setPlanQuantity(d.getPlanQuantity());
        v.setFinishedQty(d.getFinishedQty());
        v.setDefectQty(d.getDefectQty());
        v.setReworkQty(d.getReworkQty());
        v.setPlanStartDate(d.getPlanStartDate());
        v.setPlanEndDate(d.getPlanEndDate());
        v.setActualStartAt(d.getActualStartAt());
        v.setActualEndAt(d.getActualEndAt());
        v.setSalesOrderId(d.getSalesOrderId());
        v.setPriority(d.getPriority());
        v.setStatus(d.getStatus());
        v.setRemark(d.getRemark());
        v.setCreatedBy(d.getCreatedBy());
        // 展示字段：产品名取快照；创建人名来自 join，DO 中已移除，留空由上层填充
        v.setProductName(d.getProductNameSnapshot());
        return v;
    }

    /** 工单 DO 列表 → VO 列表 */
    public List<ProductionOrderVO> toVOList(List<ProductionOrderDO> list) {
        if (list == null) {
            return null;
        }
        return list.stream().map(this::toVO).collect(Collectors.toList());
    }

    /** 工单 DTO → DO */
    public ProductionOrderDO toDO(ProductionOrderSaveDTO dto) {
        if (dto == null) {
            return null;
        }
        ProductionOrderDO d = new ProductionOrderDO();
        d.setId(dto.getId());
        d.setOrderNo(dto.getOrderNo());
        d.setProductId(dto.getProductId());
        d.setPlanQuantity(dto.getPlanQuantity());
        d.setPlanStartDate(dto.getPlanStartDate());
        d.setPlanEndDate(dto.getPlanEndDate());
        d.setPriority(dto.getPriority());
        d.setSalesOrderId(dto.getSalesOrderId());
        d.setRemark(dto.getRemark());
        return d;
    }

    /** 派工任务 DO → VO */
    public OrderTaskVO toTaskVO(OrderTaskDO d) {
        if (d == null) {
            return null;
        }
        OrderTaskVO v = new OrderTaskVO();
        v.setId(d.getId());
        v.setTenantId(d.getTenantId());
        v.setCreatedAt(d.getCreatedAt());
        v.setUpdatedAt(d.getUpdatedAt());
        v.setIsDeleted(d.getIsDeleted());
        v.setOrderId(d.getOrderId());
        v.setProcessId(d.getProcessId());
        v.setProcessNameSnapshot(d.getProcessNameSnapshot());
        v.setRouteSeqNo(d.getRouteSeqNo());
        v.setAssigneeId(d.getAssigneeId());
        v.setPlanQuantity(d.getPlanQuantity());
        v.setFinishedQty(d.getFinishedQty());
        v.setStartAt(d.getStartAt());
        v.setEndAt(d.getEndAt());
        v.setStatus(d.getStatus());
        return v;
    }

    /** 派工任务 DO 列表 → VO 列表 */
    public List<OrderTaskVO> toTaskVOList(List<OrderTaskDO> list) {
        if (list == null) {
            return null;
        }
        return list.stream().map(this::toTaskVO).collect(Collectors.toList());
    }
}
