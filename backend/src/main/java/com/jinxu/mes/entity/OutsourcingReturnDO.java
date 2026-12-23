package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDate;

/** 外协回料单 */
@Data @EqualsAndHashCode(callSuper = true) @TableName("t_outsourcing_return")
public class OutsourcingReturnDO extends BaseDO {
    private String docNo;

    /** 关联发料单 */
    private Long issueId;

    private Long orderId;
    private Long supplierId;

    /** 回料日期 */
    private LocalDate returnDate;

    /** 总回料数量 */
    private BigDecimal totalQty;

    private String remark;

    private Integer status;
}
