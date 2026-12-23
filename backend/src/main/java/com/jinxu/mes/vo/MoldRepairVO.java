package com.jinxu.mes.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 修模记录响应 VO（含解析后的模具名）
 */
@Data
public class MoldRepairVO {

    private Long id;
    private Long tenantId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Boolean isDeleted;

    /** 模具ID */
    private Long moldId;
    /** 模具名称（展示） */
    private String moldName;

    /** 维修日期 */
    private LocalDate repairDate;
    /** 维修内容 */
    private String repairContent;
    /** 维修费用 */
    private BigDecimal repairCost;
    /** 完成时间（可空） */
    private LocalDateTime doneAt;
    /** 备注 */
    private String remark;
}
