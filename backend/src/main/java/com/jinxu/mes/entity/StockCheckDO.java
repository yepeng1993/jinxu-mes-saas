package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 库存盘点单（t_stock_check）
 * 表仅有 tenant_id / created_at，无 updated_at / is_deleted，故不继承 BaseDO
 */
@Data
@TableName("t_stock_check")
public class StockCheckDO {

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 租户ID（新增自动填充） */
    @TableField(fill = FieldFill.INSERT)
    private Long tenantId;

    /** 盘点单号 */
    private String checkNo;

    /** 仓库ID */
    private Long warehouseId;

    /** 盘点日期 */
    private LocalDate checkDate;

    /** 状态 1=草稿 2=已盘 */
    private Integer status;

    /** 创建时间（新增自动填充） */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
