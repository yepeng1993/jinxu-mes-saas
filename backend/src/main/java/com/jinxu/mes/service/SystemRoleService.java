package com.jinxu.mes.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jinxu.mes.assembler.RoleAssembler;
import com.jinxu.mes.common.exception.BizException;
import com.jinxu.mes.common.exception.NotFoundException;
import com.jinxu.mes.common.exception.ErrorMsg;
import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.dto.RoleSaveDTO;
import com.jinxu.mes.entity.MenuDO;
import com.jinxu.mes.entity.PermissionDO;
import com.jinxu.mes.entity.RoleDO;
import com.jinxu.mes.entity.RolePermissionDO;
import com.jinxu.mes.entity.UserRoleDO;
import com.jinxu.mes.mapper.MenuMapper;
import com.jinxu.mes.mapper.PermissionMapper;
import com.jinxu.mes.mapper.RoleMapper;
import com.jinxu.mes.mapper.RolePermissionMapper;
import com.jinxu.mes.mapper.UserRoleMapper;
import com.jinxu.mes.tenant.TenantContext;
import com.jinxu.mes.vo.MenuTreeVO;
import com.jinxu.mes.vo.RoleVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

/**
 * 角色权限服务
 */
@Service
@RequiredArgsConstructor
public class SystemRoleService {

    /** 资源名称（错误文案用） */
    private static final String RESOURCE_NAME = "角色";

    private final RoleMapper roleMapper;
    private final RolePermissionMapper rolePermissionMapper;
    private final PermissionMapper permissionMapper;
    private final UserRoleMapper userRoleMapper;
    private final MenuMapper menuMapper;
    private final RoleAssembler roleAssembler;

    /** 分页查询（按编码/名称模糊匹配，租户隔离，id 倒序） */
    public PageResult<RoleVO> page(long page, long pageSize, String keyword) {
        QueryWrapper<RoleDO> qw = new QueryWrapper<>();
        qw.eq("tenant_id", TenantContext.getTenantId());
        if (keyword != null && !keyword.isBlank()) {
            qw.and(w -> w.like("role_code", keyword).or().like("role_name", keyword));
        }
        qw.orderByDesc("id");
        Page<RoleDO> p = roleMapper.selectPage(Page.of(page, pageSize), qw);
        return PageResult.of(roleAssembler.toRoleVOList(p.getRecords()), p.getTotal(), page, pageSize);
    }

    /** 详情（含已勾选菜单 id，跨租户不可见） */
    public RoleVO getById(Long id) {
        RoleVO vo = roleAssembler.toRoleVO(requireTenantRole(id));
        vo.setMenuIds(rolePermissionMapper.selectList(
                new QueryWrapper<RolePermissionDO>().eq("role_id", id))
                .stream().map(RolePermissionDO::getPermId).toList());
        return vo;
    }

    /** 菜单树（勾选授权用） */
    public List<MenuTreeVO> menuTree() {
        List<MenuDO> all = menuMapper.selectList(new QueryWrapper<MenuDO>().eq("visible", true));
        return buildTree(all, 0L);
    }

    /** 新增或更新（编码同租户内唯一），保存时先按 roleId 删除后重建菜单关联 */
    @Transactional
    public RoleVO save(RoleSaveDTO dto) {
        RoleDO entity = roleAssembler.toRoleDO(dto);
        Long tenantId = TenantContext.getTenantId();
        if (entity.getId() == null) {
            Long exist = roleMapper.selectCount(new QueryWrapper<RoleDO>()
                    .eq("tenant_id", tenantId)
                    .eq("role_code", entity.getRoleCode()));
            if (exist > 0) {
                throw new BizException(400, ErrorMsg.basicCodeExists(RESOURCE_NAME, entity.getRoleCode()));
            }
            entity.setTenantId(tenantId);
            roleMapper.insert(entity);
        } else {
            requireTenantRole(entity.getId());
            roleMapper.updateById(entity);
        }
        rebuildPermissions(entity.getId(), dto.getMenuIds());
        return getById(entity.getId());
    }

    /** 删除（被用户-角色关联引用的角色不可删除，同时清理菜单关联） */
    @Transactional
    public void delete(Long id) {
        requireTenantRole(id);
        Long refs = userRoleMapper.selectCount(new QueryWrapper<UserRoleDO>().eq("role_id", id));
        if (refs > 0) {
            throw new BizException(ErrorMsg.basicInUse(RESOURCE_NAME));
        }
        rolePermissionMapper.delete(new QueryWrapper<RolePermissionDO>().eq("role_id", id));
        roleMapper.deleteById(id);
    }

    /** 先删后建角色-菜单关联 */
    private void rebuildPermissions(Long roleId, List<Long> menuIds) {
        rolePermissionMapper.delete(new QueryWrapper<RolePermissionDO>().eq("role_id", roleId));
        if (menuIds == null || menuIds.isEmpty()) {
            return;
        }
        for (Long menuId : menuIds) {
            ensurePermission(menuId);
            RolePermissionDO rp = new RolePermissionDO();
            rp.setRoleId(roleId);
            rp.setPermId(menuId);
            rolePermissionMapper.insert(rp);
        }
    }

    /**
     * 保证 perm_id 对应的权限存在（菜单勾选口径：菜单 id 即权限 id）。
     * t_role_permission.perm_id 外键指向 t_permission，故按菜单补齐缺失的权限行。
     */
    private void ensurePermission(Long menuId) {
        if (permissionMapper.selectById(menuId) != null) {
            return;
        }
        MenuDO menu = menuMapper.selectById(menuId);
        if (menu == null) {
            return;
        }
        PermissionDO p = new PermissionDO();
        p.setId(menuId);
        p.setPermCode("MENU_" + menuId);
        p.setPermName(menu.getMenuName());
        p.setModule(menu.getMenuCode());
        permissionMapper.insert(p);
    }

    private List<MenuTreeVO> buildTree(List<MenuDO> all, Long parentId) {
        return all.stream()
                .filter(m -> Objects.equals(m.getParentId(), parentId))
                .sorted((a, b) -> {
                    int sa = a.getSortOrder() == null ? 0 : a.getSortOrder();
                    int sb = b.getSortOrder() == null ? 0 : b.getSortOrder();
                    return Integer.compare(sa, sb);
                })
                .map(m -> {
                    MenuTreeVO vo = new MenuTreeVO();
                    vo.setId(m.getId());
                    vo.setParentId(m.getParentId());
                    vo.setMenuName(m.getMenuName());
                    vo.setChildren(buildTree(all, m.getId()));
                    return vo;
                })
                .toList();
    }

    /** 校验角色存在且属于当前租户 */
    private RoleDO requireTenantRole(Long id) {
        RoleDO role = roleMapper.selectById(id);
        if (role == null || !TenantContext.getTenantId().equals(role.getTenantId())) {
            throw new NotFoundException(ErrorMsg.basicNotFound(RESOURCE_NAME));
        }
        return role;
    }
}
