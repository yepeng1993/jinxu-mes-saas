package com.jinxu.mes.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.jinxu.mes.entity.MenuDO;
import com.jinxu.mes.entity.RoleDO;
import com.jinxu.mes.entity.RolePermissionDO;
import com.jinxu.mes.entity.UserRoleDO;
import com.jinxu.mes.mapper.MenuMapper;
import com.jinxu.mes.mapper.RoleMapper;
import com.jinxu.mes.mapper.RolePermissionMapper;
import com.jinxu.mes.mapper.UserRoleMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 菜单查询服务
 * <p>按当前登录用户的角色计算可见菜单：</p>
 * <ul>
 *   <li>拥有 ADMIN 角色的用户可见全部已启用菜单；</li>
 *   <li>其余用户按「用户 → 角色 → 菜单权限（t_role_permission.perm_id 即菜单 id）」取交集；</li>
 *   <li>自动补齐父级菜单，避免出现「有子菜单却无父菜单」的断链。</li>
 * </ul>
 * <p>菜单为平台级数据（t_menu 无 tenant_id），故此处不做租户过滤。</p>
 */
@Service
@RequiredArgsConstructor
public class MenuQueryService {

    /** 超级管理员角色编码（该角色默认拥有全部菜单） */
    private static final String ADMIN_ROLE_CODE = "ADMIN";
    /** 顶级菜单的父 id */
    private static final Long ROOT_PARENT_ID = 0L;

    private final MenuMapper menuMapper;
    private final UserRoleMapper userRoleMapper;
    private final RoleMapper roleMapper;
    private final RolePermissionMapper rolePermissionMapper;

    /**
     * 查询指定用户可见的菜单（扁平列表，已按可见性与角色过滤）
     *
     * @param userId 用户 id
     * @return 可见菜单列表；无任何角色权限时返回空列表
     */
    public List<MenuDO> listVisibleMenus(Long userId) {
        List<MenuDO> allMenus = menuMapper.selectList(new QueryWrapper<MenuDO>().eq("visible", true));
        List<Long> roleIds = listRoleIds(userId);
        if (roleIds.isEmpty()) {
            return new ArrayList<>();
        }
        // 超级管理员不受菜单授权限制
        if (hasAdminRole(roleIds)) {
            return allMenus;
        }
        Set<Long> allowedIds = listAllowedMenuIds(roleIds);
        if (allowedIds.isEmpty()) {
            return new ArrayList<>();
        }
        Set<Long> visibleIds = withAncestors(allMenus, allowedIds);
        return allMenus.stream()
                .filter(menu -> visibleIds.contains(menu.getId()))
                .collect(Collectors.toList());
    }

    /** 查询用户关联的角色 id 列表 */
    private List<Long> listRoleIds(Long userId) {
        return userRoleMapper.selectList(new QueryWrapper<UserRoleDO>().eq("user_id", userId))
                .stream()
                .map(UserRoleDO::getRoleId)
                .collect(Collectors.toList());
    }

    /** 判断角色集合中是否包含超级管理员 */
    private boolean hasAdminRole(List<Long> roleIds) {
        Long count = roleMapper.selectCount(new QueryWrapper<RoleDO>()
                .in("id", roleIds)
                .eq("role_code", ADMIN_ROLE_CODE));
        return count != null && count > 0;
    }

    /** 查询角色集合已授权的菜单 id 集合（perm_id 即菜单 id） */
    private Set<Long> listAllowedMenuIds(List<Long> roleIds) {
        return rolePermissionMapper.selectList(new QueryWrapper<RolePermissionDO>().in("role_id", roleIds))
                .stream()
                .map(RolePermissionDO::getPermId)
                .collect(Collectors.toSet());
    }

    /**
     * 补齐父级菜单 id：沿 parent_id 向上回溯，直到顶级。
     * 避免只授权子菜单时父菜单缺失导致前端无法渲染该分支。
     */
    private Set<Long> withAncestors(List<MenuDO> allMenus, Set<Long> allowedIds) {
        Map<Long, MenuDO> menuById = new HashMap<>(allMenus.size());
        for (MenuDO menu : allMenus) {
            menuById.put(menu.getId(), menu);
        }
        Set<Long> visibleIds = new HashSet<>(allowedIds);
        for (Long id : allowedIds) {
            MenuDO current = menuById.get(id);
            while (current != null && !Objects.equals(current.getParentId(), ROOT_PARENT_ID)) {
                Long parentId = current.getParentId();
                if (parentId == null || !visibleIds.add(parentId)) {
                    break;
                }
                current = menuById.get(parentId);
            }
        }
        return visibleIds;
    }
}
