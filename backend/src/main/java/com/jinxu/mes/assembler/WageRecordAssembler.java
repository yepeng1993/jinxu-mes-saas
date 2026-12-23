package com.jinxu.mes.assembler;

import com.jinxu.mes.dto.WageRecordSaveDTO;
import com.jinxu.mes.entity.WageRecordDO;
import com.jinxu.mes.vo.WageRecordVO;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 计件工资单 DO / DTO / VO 转换器
 */
@Component
public class WageRecordAssembler {

    /** 计件工资单 DO → VO（员工/工单/工序名称由 Service 回填） */
    public WageRecordVO toVO(WageRecordDO s) {
        if (s == null) {
            return null;
        }
        WageRecordVO vo = new WageRecordVO();
        vo.setId(s.getId());
        vo.setTenantId(s.getTenantId());
        vo.setPeriod(s.getPeriod());
        vo.setUserId(s.getUserId());
        vo.setOrderId(s.getOrderId());
        vo.setProcessId(s.getProcessId());
        vo.setFinishQty(s.getFinishQty());
        vo.setUnitPrice(s.getUnitPrice());
        vo.setAmount(s.getAmount());
        vo.setRemark(s.getRemark());
        return vo;
    }

    /** 计件工资单 DO 列表 → VO 列表 */
    public List<WageRecordVO> toVOList(List<WageRecordDO> sources) {
        List<WageRecordVO> list = new ArrayList<>(sources.size());
        for (WageRecordDO s : sources) {
            list.add(toVO(s));
        }
        return list;
    }

    /** 计件工资单 DTO → DO */
    public WageRecordDO toDO(WageRecordSaveDTO dto) {
        if (dto == null) {
            return null;
        }
        WageRecordDO d = new WageRecordDO();
        d.setId(dto.getId());
        d.setPeriod(dto.getPeriod());
        d.setUserId(dto.getUserId());
        d.setOrderId(dto.getOrderId());
        d.setProcessId(dto.getProcessId());
        d.setFinishQty(dto.getFinishQty());
        d.setUnitPrice(dto.getUnitPrice());
        d.setRemark(dto.getRemark());
        return d;
    }
}
