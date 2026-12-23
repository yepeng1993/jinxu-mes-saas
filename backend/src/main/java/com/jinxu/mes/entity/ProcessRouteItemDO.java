package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 工艺路线工序明细（t_process_route_item）
 * <p>表无 tenant_id / 审计列，租户隔离经 route_id 关联 t_process_route 保证。</p>
 */
@Data
@TableName("t_process_route_item")
public class ProcessRouteItemDO {

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属工艺路线ID */
    private Long routeId;

    /** 工序顺序号（路线内升序，决定派工任务先后） */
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
