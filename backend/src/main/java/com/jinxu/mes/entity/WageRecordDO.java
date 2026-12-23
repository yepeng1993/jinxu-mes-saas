package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 计件工资单
 * <p>表 t_wage_record 无 created_at / updated_at / is_deleted 列，故不继承 BaseDO。</p>
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("t_wage_record")
public class WageRecordDO {

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** ★ 多租户隔离 */
    @TableField(fill = FieldFill.INSERT)
    private Long tenantId;

    /** 工资期间 yyyy-MM */
    private String period;

    /** 员工用户ID */
    private Long userId;

    /** 关联工单ID（可空） */
    private Long orderId;

    /** 关联工序ID（可空） */
    private Long processId;

    /** 完成数量 */
    private BigDecimal finishQty;

    /** 计件单价 */
    private BigDecimal unitPrice;

    /** 计件金额 = 完成数量 × 单价 */
    private BigDecimal amount;

    /** 备注 */
    private String remark;
}
