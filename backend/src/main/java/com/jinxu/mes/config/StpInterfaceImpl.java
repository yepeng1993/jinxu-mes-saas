package com.jinxu.mes.config;

import cn.dev33.satoken.stp.StpInterface;
import com.jinxu.mes.entity.UserDO;
import com.jinxu.mes.mapper.PermissionMapper;
import com.jinxu.mes.mapper.UserMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;

/**
 * Sa-Token 权限数据源：告诉框架「当前登录用户拥有哪些角色 / 权限码」。
 *
 * <p>角色取自 {@code t_user.role_type}（单值字符串），权限码取自
 * 「用户 → t_user_role → t_role_permission → t_permission.perm_code」链路。</p>
 *
 * <p><b>为何异常 / 查不到时返回空集合</b>：本方法是 Sa-Token 的全局回调，可能在任何线程、
 * 任何时机被触发；空集合等价于「不具备任何角色/权限」，即 fail-closed（默认拒绝）。
 * 相比抛异常或返回全量权限，空集合既能保证鉴权结果可控，又不会因一次 DB 抖动
 * 而误判为「有权限」造成越权，是最安全的默认值。</p>
 */
@Slf4j
@Component
public class StpInterfaceImpl implements StpInterface {

    /** 状态：正常 */
    private static final int STATUS_ENABLED = 1;

    private final UserMapper userMapper;
    private final PermissionMapper permissionMapper;

    public StpInterfaceImpl(UserMapper userMapper, PermissionMapper permissionMapper) {
        this.userMapper = userMapper;
        this.permissionMapper = permissionMapper;
    }

    /**
     * 返回账号所拥有的角色标识集合（本项目角色即 t_user.role_type）。
     *
     * <p>使用按主键、且显式豁免多租户插件的查询：请求链路上虽有租户上下文，
     * 但本回调可能被 Sa-Token 在缺少租户上下文的线程中调用，故必须避免因
     * 上下文缺失而抛 IllegalStateException。</p>
     */
    @Override
    public List<String> getRoleList(Object loginId, String loginType) {
        Long userId = toUserId(loginId);
        if (userId == null) {
            return Collections.emptyList();
        }
        try {
            UserDO user = userMapper.selectRoleAndStatusById(userId);
            // 查不到、无角色、或被禁用（status != 1）一律视为无角色
            if (user == null || user.getRoleType() == null || user.getRoleType().isBlank()
                    || !Integer.valueOf(STATUS_ENABLED).equals(user.getStatus())) {
                return Collections.emptyList();
            }
            return Collections.singletonList(user.getRoleType());
        } catch (Exception e) {
            log.warn("[Auth] 加载用户角色失败, userId={}, err={}", userId, e.getMessage());
            return Collections.emptyList();
        }
    }

    /**
     * 返回账号所拥有的权限码集合（t_permission.perm_code）。
     *
     * <p>查询链路中的关联表可能含 tenant_id 列，为免租户上下文缺失时插件拼条件报错，
     * 对应 Mapper 方法已加 {@code @InterceptorIgnore} 豁免；loginId 即用户主键，
     * 结果天然限定在本人数据内。</p>
     */
    @Override
    public List<String> getPermissionList(Object loginId, String loginType) {
        Long userId = toUserId(loginId);
        if (userId == null) {
            return Collections.emptyList();
        }
        try {
            List<String> codes = permissionMapper.selectPermCodesByUserId(userId);
            return codes == null ? Collections.emptyList() : codes;
        } catch (Exception e) {
            log.warn("[Auth] 加载用户权限码失败, userId={}, err={}", userId, e.getMessage());
            return Collections.emptyList();
        }
    }

    /** 将 loginId 统一转换为 Long（存储/序列化后可能是 Integer/Long/String） */
    private Long toUserId(Object loginId) {
        if (loginId == null) {
            return null;
        }
        if (loginId instanceof Number n) {
            return n.longValue();
        }
        try {
            return Long.valueOf(loginId.toString());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
