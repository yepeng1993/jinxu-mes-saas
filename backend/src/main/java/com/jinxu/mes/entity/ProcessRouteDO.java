package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 工艺路线（t_process_route）
 * <p>表仅有 created_at，无 updated_at / is_deleted 列，故不继承 BaseDO，仅 tenant_id 自动填充。</p>
 */
@Data
@TableName("t_process_route")
public class ProcessRouteDO {

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 租户ID（新增自动填充） */
    @TableField(fill = FieldFill.INSERT)
    private Long tenantId;

    /** 所属产品ID */
    private Long productId;

    /** 路线名称 */
    private String routeName;

    /** 是否默认路线（同一产品通常仅一条默认） */
    private Boolean isDefault;

    /** 备注 */
    private String remark;

    /** 创建时间（新增自动填充） */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
