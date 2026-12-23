package com.jinxu.mes.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.jinxu.mes.entity.StockInItemDO;
import org.apache.ibatis.annotations.Mapper;

/**
 * 入库单明细 Mapper
 */
@Mapper
public interface StockInItemMapper extends BaseMapper<StockInItemDO> {
}
