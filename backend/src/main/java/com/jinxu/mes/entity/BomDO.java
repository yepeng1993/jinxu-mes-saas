package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;

/**
 * BOM（物料清单，t_bom）
 * 表无审计/逻辑删除列，仅 tenant_id 隔离，故不继承 BaseDO
 */
@Data
@TableName("t_bom")
public class BomDO {

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 租户ID（新增自动填充） */
    @TableField(fill = FieldFill.INSERT)
    private Long tenantId;

    /** 所属产品ID */
    private Long productId;

    /** 父BOM行ID（可空，支持多级） */
    private Long parentBomId;

    /** 物料ID */
    private Long materialId;

    /** 用量 */
    private BigDecimal quantity;

    /** 损耗率 */
    private BigDecimal scrapRate;

    /** 备注 */
    private String remark;
}
