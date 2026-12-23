package com.jinxu.mes.assembler;

import com.jinxu.mes.dto.SalesOrderItemDTO;
import com.jinxu.mes.dto.SalesOrderSaveDTO;
import com.jinxu.mes.entity.CustomerDO;
import com.jinxu.mes.entity.MaterialDO;
import com.jinxu.mes.entity.SalesOrderDO;
import com.jinxu.mes.entity.SalesOrderItemDO;
import com.jinxu.mes.mapper.CustomerMapper;
import com.jinxu.mes.mapper.MaterialMapper;
import com.jinxu.mes.vo.SalesOrderItemVO;
import com.jinxu.mes.vo.SalesOrderVO;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 销售订单 DTO / DO / VO 转换器（负责解析客户名称、物料编码与名称）
 */
@Component
@RequiredArgsConstructor
public class SalesOrderAssembler {

    private final CustomerMapper customerMapper;
    private final MaterialMapper materialMapper;

    /**
     * 请求 DTO -> 单据头 DO（tenantId / createdBy 由 service 填充）
     */
    public SalesOrderDO toDO(SalesOrderSaveDTO dto) {
        SalesOrderDO po = new SalesOrderDO();
        BeanUtils.copyProperties(dto, po);
        return po;
    }

    /**
     * 请求 DTO 明细列表 -> 明细 DO 列表
     */
    public List<SalesOrderItemDO> toItemDOList(List<SalesOrderItemDTO> items) {
        List<SalesOrderItemDO> list = new ArrayList<>();
        if (items == null) {
            return list;
        }
        for (SalesOrderItemDTO dto : items) {
            SalesOrderItemDO po = new SalesOrderItemDO();
            BeanUtils.copyProperties(dto, po);
            list.add(po);
        }
        return list;
    }

    /**
     * 单据头 DO + 明细 DO 列表 -> VO
     */
    public SalesOrderVO toVO(SalesOrderDO po, List<SalesOrderItemDO> items) {
        SalesOrderVO vo = new SalesOrderVO();
        BeanUtils.copyProperties(po, vo);
        vo.setCustomerName(resolveCustomerName(po.getCustomerId()));
        vo.setItems(toItemVOList(items));
        return vo;
    }

    /**
     * 明细 DO 列表 -> VO 列表
     */
    public List<SalesOrderItemVO> toItemVOList(List<SalesOrderItemDO> items) {
        List<SalesOrderItemVO> list = new ArrayList<>();
        if (items == null) {
            return list;
        }
        for (SalesOrderItemDO po : items) {
            list.add(toItemVO(po));
        }
        return list;
    }

    private SalesOrderItemVO toItemVO(SalesOrderItemDO po) {
        SalesOrderItemVO vo = new SalesOrderItemVO();
        BeanUtils.copyProperties(po, vo);
        MaterialDO material = po.getMaterialId() == null ? null : materialMapper.selectById(po.getMaterialId());
        if (material != null) {
            vo.setMaterialCode(material.getMaterialCode());
            vo.setMaterialName(material.getMaterialName());
        }
        return vo;
    }

    private String resolveCustomerName(Long customerId) {
        if (customerId == null) {
            return null;
        }
        CustomerDO customer = customerMapper.selectById(customerId);
        return customer == null ? null : customer.getCustomerName();
    }
}
