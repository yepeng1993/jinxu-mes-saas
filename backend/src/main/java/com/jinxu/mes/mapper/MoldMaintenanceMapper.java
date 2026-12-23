package com.jinxu.mes.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.jinxu.mes.entity.MoldMaintenanceDO;
import org.apache.ibatis.annotations.Mapper;

/**
 * 模具保养计划 Mapper。
 *
 * <p>一期仅用于预警扫描的只读查询（按 queryWrapper 显式指定列，严禁 {@code SELECT *}）。</p>
 */
@Mapper
public interface MoldMaintenanceMapper extends BaseMapper<MoldMaintenanceDO> {
}
