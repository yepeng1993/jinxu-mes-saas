package com.jinxu.mes.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.jinxu.mes.entity.RemnantDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * ★ 余料台账 Mapper
 */
@Mapper
public interface RemnantMapper extends BaseMapper<RemnantDO> {

    /**
     * 根据来源工单查询剩余可用余料（status=1 可用）。
     *
     * <p>显式列出字段而非 {@code SELECT *}（《阿里巴巴Java开发手册》MySQL 规约强制要求），
     * 避免表结构变更时结果集错位、以及不必要的列传输。</p>
     *
     * @param tenantId 租户ID
     * @param orderId  来源工单ID
     * @return 可用余料列表
     */
    @Select("SELECT id, tenant_id, remnant_no, source_order_id, material_id, material_grade, "
            + "thickness_mm, width_mm, length_mm, weight_kg, warehouse_id, location_id, status, "
            + "is_auto_gen, used_by_out_id, remark, created_at, updated_at, is_deleted FROM t_remnant "
            + "WHERE tenant_id = #{tenantId} AND source_order_id = #{orderId} "
            + "AND status = 1 AND is_deleted = FALSE "
            + "ORDER BY created_at DESC")
    List<RemnantDO> selectAvailableBySourceOrder(@Param("tenantId") Long tenantId, @Param("orderId") Long orderId);
}
