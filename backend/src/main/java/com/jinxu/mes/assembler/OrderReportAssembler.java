package com.jinxu.mes.assembler;

import com.jinxu.mes.dto.OrderReportCreateDTO;
import com.jinxu.mes.entity.OrderReportDO;
import com.jinxu.mes.vo.OrderReportVO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 报工 DO / DTO / VO 转换器
 */
@Component
public class OrderReportAssembler {

    /** DO → VO */
    public OrderReportVO toVO(OrderReportDO d) {
        if (d == null) {
            return null;
        }
        OrderReportVO v = new OrderReportVO();
        v.setId(d.getId());
        v.setTenantId(d.getTenantId());
        v.setCreatedAt(d.getCreatedAt());
        v.setUpdatedAt(d.getUpdatedAt());
        v.setIsDeleted(d.getIsDeleted());
        v.setOrderId(d.getOrderId());
        v.setTaskId(d.getTaskId());
        v.setReporterId(d.getReporterId());
        v.setTeamId(d.getTeamId());
        v.setFinishQty(d.getFinishQty());
        v.setDefectQty(d.getDefectQty());
        v.setReworkQty(d.getReworkQty());
        v.setReportTime(d.getReportTime());
        v.setDurationMin(d.getDurationMin());
        v.setRemark(d.getRemark());
        return v;
    }

    /** DO 列表 → VO 列表 */
    public List<OrderReportVO> toVOList(List<OrderReportDO> list) {
        if (list == null) {
            return null;
        }
        return list.stream().map(this::toVO).collect(Collectors.toList());
    }

    /** DTO → DO（仅映射前端可提交字段，其余由 service 落库时填充） */
    public OrderReportDO toDO(OrderReportCreateDTO dto) {
        if (dto == null) {
            return null;
        }
        OrderReportDO d = new OrderReportDO();
        d.setOrderId(dto.getOrderId());
        d.setTaskId(dto.getTaskId());
        d.setFinishQty(dto.getFinishQty());
        d.setDefectQty(dto.getDefectQty());
        d.setReworkQty(dto.getReworkQty());
        d.setDurationMin(dto.getDurationMin());
        d.setRemark(dto.getRemark());
        return d;
    }
}
