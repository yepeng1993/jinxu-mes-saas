package com.jinxu.mes.assembler;

import com.jinxu.mes.entity.OrderCostDO;
import com.jinxu.mes.vo.OrderCostVO;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 工单成本 DO ↔ VO 转换器
 */
@Component
public class OrderCostAssembler {

    /** DO → VO */
    public OrderCostVO toVO(OrderCostDO source) {
        if (source == null) {
            return null;
        }
        OrderCostVO vo = new OrderCostVO();
        vo.setId(source.getId());
        vo.setTenantId(source.getTenantId());
        vo.setOrderId(source.getOrderId());
        vo.setMaterialCost(source.getMaterialCost());
        vo.setOutsourceCost(source.getOutsourceCost());
        vo.setLaborCost(source.getLaborCost());
        vo.setMfgOverhead(source.getMfgOverhead());
        vo.setTotalCost(source.getTotalCost());
        vo.setRevenue(source.getRevenue());
        vo.setGrossProfit(source.getGrossProfit());
        vo.setGrossProfitRate(source.getGrossProfitRate());
        vo.setCalcTime(source.getCalcTime());
        // orderNo / productName 非表字段，由业务层按需填充
        return vo;
    }

    /** DO 列表 → VO 列表 */
    public List<OrderCostVO> toVOList(List<OrderCostDO> sources) {
        if (sources == null) {
            return null;
        }
        List<OrderCostVO> list = new ArrayList<>(sources.size());
        for (OrderCostDO source : sources) {
            list.add(toVO(source));
        }
        return list;
    }
}
