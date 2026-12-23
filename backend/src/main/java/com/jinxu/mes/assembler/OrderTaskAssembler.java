package com.jinxu.mes.assembler;

import com.jinxu.mes.dto.OrderTaskSaveDTO;
import com.jinxu.mes.entity.OrderTaskDO;
import com.jinxu.mes.vo.OrderTaskVO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 派工任务 DO / DTO / VO 转换器
 */
@Component
public class OrderTaskAssembler {

    /** 请求 DTO → DO */
    public OrderTaskDO toDO(OrderTaskSaveDTO dto) {
        if (dto == null) {
            return null;
        }
        OrderTaskDO d = new OrderTaskDO();
        d.setId(dto.getId());
        d.setOrderId(dto.getOrderId());
        d.setProcessId(dto.getProcessId());
        d.setProcessNameSnapshot(dto.getProcessNameSnapshot());
        d.setRouteSeqNo(dto.getRouteSeqNo());
        d.setAssigneeId(dto.getAssigneeId());
        d.setTeamId(dto.getTeamId());
        d.setPlanQuantity(dto.getPlanQuantity());
        d.setRemark(dto.getRemark());
        return d;
    }

    /** DO → VO */
    public OrderTaskVO toVO(OrderTaskDO d) {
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
        v.setTeamId(d.getTeamId());
        v.setPlanQuantity(d.getPlanQuantity());
        v.setFinishedQty(d.getFinishedQty());
        v.setDefectQty(d.getDefectQty());
        v.setStartAt(d.getStartAt());
        v.setEndAt(d.getEndAt());
        v.setStatus(d.getStatus());
        v.setRemark(d.getRemark());
        return v;
    }

    public List<OrderTaskVO> toVOList(List<OrderTaskDO> list) {
        if (list == null) {
            return null;
        }
        return list.stream().map(this::toVO).collect(Collectors.toList());
    }
}
