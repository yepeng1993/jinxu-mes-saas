package com.jinxu.mes.assembler;

import com.jinxu.mes.dto.DeliveryNoteItemDTO;
import com.jinxu.mes.dto.DeliveryNoteSaveDTO;
import com.jinxu.mes.entity.CustomerDO;
import com.jinxu.mes.entity.DeliveryNoteDO;
import com.jinxu.mes.entity.DeliveryNoteItemDO;
import com.jinxu.mes.entity.MaterialDO;
import com.jinxu.mes.entity.SalesOrderDO;
import com.jinxu.mes.mapper.CustomerMapper;
import com.jinxu.mes.mapper.MaterialMapper;
import com.jinxu.mes.mapper.SalesOrderMapper;
import com.jinxu.mes.vo.DeliveryNoteItemVO;
import com.jinxu.mes.vo.DeliveryNoteVO;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 送货单 DTO / DO / VO 转换器（负责解析客户名称、关联销售单号、物料编码与名称）
 */
@Component
@RequiredArgsConstructor
public class DeliveryNoteAssembler {

    private final CustomerMapper customerMapper;
    private final MaterialMapper materialMapper;
    private final SalesOrderMapper salesOrderMapper;

    /**
     * 请求 DTO -> 单据头 DO（tenantId / createdBy 由 service 填充）
     */
    public DeliveryNoteDO toDO(DeliveryNoteSaveDTO dto) {
        DeliveryNoteDO po = new DeliveryNoteDO();
        BeanUtils.copyProperties(dto, po);
        return po;
    }

    /**
     * 请求 DTO 明细列表 -> 明细 DO 列表
     */
    public List<DeliveryNoteItemDO> toItemDOList(List<DeliveryNoteItemDTO> items) {
        List<DeliveryNoteItemDO> list = new ArrayList<>();
        if (items == null) {
            return list;
        }
        for (DeliveryNoteItemDTO dto : items) {
            DeliveryNoteItemDO po = new DeliveryNoteItemDO();
            BeanUtils.copyProperties(dto, po);
            list.add(po);
        }
        return list;
    }

    /**
     * 单据头 DO + 明细 DO 列表 -> VO
     */
    public DeliveryNoteVO toVO(DeliveryNoteDO po, List<DeliveryNoteItemDO> items) {
        DeliveryNoteVO vo = new DeliveryNoteVO();
        BeanUtils.copyProperties(po, vo);
        vo.setCustomerName(resolveCustomerName(po.getCustomerId()));
        vo.setSalesOrderNo(resolveSalesOrderNo(po.getSalesOrderId()));
        vo.setItems(toItemVOList(items));
        return vo;
    }

    /**
     * 明细 DO 列表 -> VO 列表
     */
    public List<DeliveryNoteItemVO> toItemVOList(List<DeliveryNoteItemDO> items) {
        List<DeliveryNoteItemVO> list = new ArrayList<>();
        if (items == null) {
            return list;
        }
        for (DeliveryNoteItemDO po : items) {
            list.add(toItemVO(po));
        }
        return list;
    }

    private DeliveryNoteItemVO toItemVO(DeliveryNoteItemDO po) {
        DeliveryNoteItemVO vo = new DeliveryNoteItemVO();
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

    private String resolveSalesOrderNo(Long salesOrderId) {
        if (salesOrderId == null) {
            return null;
        }
        SalesOrderDO order = salesOrderMapper.selectById(salesOrderId);
        return order == null ? null : order.getOrderNo();
    }
}
