package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 外协发料单
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_outsourcing_issue")
public class OutsourcingIssueDO extends BaseDO {

    /** 发料单号 */
    private String docNo;

    /** 绑定工单 */
    private Long orderId;

    /** 供应商（外协厂） */
    private Long supplierId;

    /** 发料日期 */
    private LocalDate issueDate;

    /** 总数量 */
    private BigDecimal totalQty;

    private String remark;

    /** 状态 1草稿 2已发料 */
    private Integer status;
}
