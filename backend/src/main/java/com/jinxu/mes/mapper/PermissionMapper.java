package com.jinxu.mes.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.jinxu.mes.entity.PermissionDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface PermissionMapper extends BaseMapper<PermissionDO> {

    /**
     * 权限加载专用：按用户查询其全部权限码。
     *
     * <p>链路：{@code t_user_role → t_role_permission → t_permission.perm_code}。
     * 供 Sa-Token 的 {@code StpInterface#getPermissionList} 回调使用，可能在任何线程被调用，
     * 未必存在租户上下文；关联表可能含 tenant_id 列，故整条 SQL 显式豁免多租户插件，
     * 由 {@code user_id} 约束到本人数据，避免跨租户泄露。</p>
     *
     * @param userId 用户主键（即 Sa-Token 的 loginId）
     * @return 权限码列表；无权限返回空列表
     */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT DISTINCT p.perm_code FROM t_user_role ur "
            + "JOIN t_role_permission rp ON rp.role_id = ur.role_id "
            + "JOIN t_permission p ON p.id = rp.perm_id "
            + "WHERE ur.user_id = #{userId} AND p.perm_code IS NOT NULL")
    List<String> selectPermCodesByUserId(@Param("userId") Long userId);
}
