package com.jinxu.mes.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 工艺路线工序明细响应 VO（前端展示产品工艺路线）
 */
@Data
public class ProcessRouteItemVO {

    /** 明细主键 */
    private Long id;

    /** 所属工艺路线ID */
    private Long routeId;

    /** 工序顺序号 */
    private Integer seqNo;

    /** 工序ID */
    private Long processId;

    /** 工序名称快照 */
    private String processNameSnapshot;

    /** 工序单价快照 */
    private BigDecimal unitPrice;

    /** 标准工时快照（分钟/件） */
    private BigDecimal standardTime;

    /** 是否外协工序 */
    private Boolean isOutsource;

    /** 备注 */
    private String remark;
}
