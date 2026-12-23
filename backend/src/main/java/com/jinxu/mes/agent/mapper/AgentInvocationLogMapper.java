package com.jinxu.mes.agent.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.jinxu.mes.agent.entity.AgentInvocationLogDO;
import org.apache.ibatis.annotations.Mapper;

/**
 * 能力调用日志 Mapper。
 */
@Mapper
public interface AgentInvocationLogMapper extends BaseMapper<AgentInvocationLogDO> {
}
