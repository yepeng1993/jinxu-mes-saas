package com.jinxu.mes.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.jinxu.mes.entity.*;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface UserMapper extends BaseMapper<UserDO> {

    /**
     * 登录专用：按「租户编码解析出的租户ID + 用户名」查询用户。
     *
     * <p>登录发生在鉴权之前，此时不存在租户上下文，多租户插件无法注入 {@code tenant_id}；
     * 若不放行会直接抛异常打挂登录。故此处显式豁免租户插件，并由 SQL 自身约束
     * {@code tenant_id}——租户ID 来自 {@code t_tenant.tenant_code} 的服务端解析结果，
     * 不接受客户端直接传入，安全性等价且更明确。</p>
     *
     * <p>该豁免<b>只作用于本方法</b>，{@code UserMapper} 其它方法（如 {@code selectById}）
     * 仍受多租户插件保护，不影响用户数据的租户隔离。</p>
     *
     * @param tenantId 租户ID（服务端解析，非客户端直传）
     * @param username 用户名
     * @return 用户信息；不存在返回 {@code null}
     */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT id, tenant_id, username, password_hash, real_name, phone, email, role_type, status "
            + "FROM t_user WHERE tenant_id = #{tenantId} AND username = #{username} AND is_deleted = FALSE")
    UserDO selectByTenantAndUsername(@Param("tenantId") Long tenantId, @Param("username") String username);

    /**
     * 角色加载专用：按主键查询用户的 role_type / status。
     *
     * <p>供 Sa-Token 的 {@code StpInterface#getRoleList} 回调使用。该回调可能在任何线程被
     * 调用，未必存在租户上下文，故显式豁免多租户插件，避免因缺少上下文抛
     * {@code IllegalStateException}；主键全局唯一，按 id 定位不引入跨租户问题。</p>
     *
     * @param id 用户主键（即 Sa-Token 的 loginId）
     * @return 用户信息；不存在返回 {@code null}
     */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT id, tenant_id, username, real_name, role_type, status "
            + "FROM t_user WHERE id = #{id} AND is_deleted = FALSE")
    UserDO selectRoleAndStatusById(@Param("id") Long id);
}
