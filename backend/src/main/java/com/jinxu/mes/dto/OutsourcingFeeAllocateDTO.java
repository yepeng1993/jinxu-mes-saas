package com.jinxu.mes.dto;

import lombok.Data;

import java.util.List;

/**
 * 费用单重新分摊请求
 */
@Data
public class OutsourcingFeeAllocateDTO {

    /** 参与分摊的工单列表 */
    private List<Long> orderIds;
}
