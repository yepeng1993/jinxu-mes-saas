package com.jinxu.mes.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;

/**
 * 不良原因字典
 * <p>表 t_defect_reason 仅含 id / tenant_id / code / name / category，无审计与逻辑删除列，
 * 故不继承 BaseDO，避免 MyBatis-Plus 拼出并不存在的 created_at、updated_at、is_deleted 列。</p>
 */
@Data
@TableName("t_defect_reason")
public class DefectReasonDO implements Serializable {

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 租户ID */
    private Long tenantId;

    /** 原因编码 */
    private String code;

    /** 原因名称 */
    private String name;

    /** 原因分类（尺寸 / 外观 / 工艺等） */
    private String category;
}
