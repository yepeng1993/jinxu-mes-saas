package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 模具保养计划（t_mold_maintenance）。
 *
 * <p>该表仅有业务字段，无 {@code created_at/updated_at/is_deleted}，故不继承 {@link BaseDO}，
 * 与 {@link TenantDO} 的处理方式一致。一期仅用于预警扫描的只读查询。</p>
 */
@Data
@TableName("t_mold_maintenance")
public class MoldMaintenanceDO {

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 租户ID（本表无逻辑删除列，直接映射） */
    private Long tenantId;

    /** 模具ID */
    private Long moldId;

    /** 计划保养日期 */
    private LocalDate planDate;

    /** 达到多少冲次保养 */
    private Long planStroke;

    /** 保养内容 */
    private String content;

    /** 状态：1=待办 2=已完成 3=跳过 */
    private Integer status;

    /** 完成时间 */
    private LocalDateTime doneAt;

    /** 备注 */
    private String remark;
}
