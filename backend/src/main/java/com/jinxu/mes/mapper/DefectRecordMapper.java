package com.jinxu.mes.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.jinxu.mes.entity.*;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

@Mapper
public interface DefectRecordMapper extends BaseMapper<DefectRecordDO> {

    /**
     * 不良原因 TOP 排行（按当前租户聚合，左连不良原因字典取名称）
     *
     * @param tenantId 租户 ID
     * @param limit    取前 N 条
     * @return 每行含 name / value
     */
    @Select("""
            SELECT COALESCE(r.name, '未分类') AS name,
                   COALESCE(SUM(d.defect_qty), 0) AS value
              FROM t_defect_record d
              LEFT JOIN t_defect_reason r
                     ON r.id = d.defect_reason_id AND r.tenant_id = d.tenant_id
             WHERE d.tenant_id = #{tenantId} AND d.is_deleted = FALSE
             GROUP BY r.name, d.defect_reason_id
             ORDER BY value DESC
             LIMIT #{limit}
            """)
    List<Map<String, Object>> selectDefectTop(@Param("tenantId") Long tenantId, @Param("limit") int limit);
}
