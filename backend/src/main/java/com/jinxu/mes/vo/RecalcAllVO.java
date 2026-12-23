package com.jinxu.mes.vo;

import lombok.Data;

/** 批量重算结果 VO */
@Data
public class RecalcAllVO {
    /** 成功重算的工单数（JSON key 仍为 recalced） */
    private int recalced;
}
