package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 送货单（t_delivery_note）
 * <p>该表无 updated_at / is_deleted，故不继承 BaseDO；仅 tenant_id 在 insert 时自动填充。</p>
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("t_delivery_note")
public class DeliveryNoteDO {

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 多租户隔离（insert 自动填充） */
    @TableField(fill = FieldFill.INSERT)
    private Long tenantId;

    /** 送货单号 */
    private String noteNo;

    /** 关联销售订单（可空） */
    private Long salesOrderId;

    /** 客户ID */
    private Long customerId;

    /** 送货日期 */
    private LocalDate deliveryDate;

    /** 签收人 */
    private String signedBy;

    /** 签收时间 */
    private LocalDateTime signedAt;

    /** 备注 */
    private String remark;

    /** 状态：1 草稿 / 2 已发货 / 3 已签收 */
    private Integer status;

    /** 创建人 */
    private Long createdBy;

    /** 创建时间（DB 默认 CURRENT_TIMESTAMP） */
    private LocalDateTime createdAt;
}
