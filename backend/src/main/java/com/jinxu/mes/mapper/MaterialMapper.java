package com.jinxu.mes.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.jinxu.mes.entity.MaterialDO;
import org.apache.ibatis.annotations.Mapper;

/**
 * 物料（含板材）Mapper
 */
@Mapper
public interface MaterialMapper extends BaseMapper<MaterialDO> {
}
