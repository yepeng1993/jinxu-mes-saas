package com.jinxu.mes.controller;

import cn.dev33.satoken.annotation.SaCheckRole;
import cn.dev33.satoken.annotation.SaMode;
import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.common.result.R;
import com.jinxu.mes.dto.RoleSaveDTO;
import com.jinxu.mes.service.SystemRoleService;
import com.jinxu.mes.vo.MenuTreeVO;
import com.jinxu.mes.vo.RoleVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 系统 - 角色权限接口
 */
@Tag(name = "系统-角色权限", description = "租户内角色 CRUD 与菜单授权")
// 角色权限为高权限操作，仅 ADMIN / BOSS 可访问（OR 模式：具备其一即可）
@SaCheckRole(value = {"ADMIN", "BOSS"}, mode = SaMode.OR)
@RestController
@RequestMapping("/system/role")
@RequiredArgsConstructor
public class SystemRoleController {

    private final SystemRoleService systemRoleService;

    @Operation(summary = "角色分页查询")
    @GetMapping("/page")
    public R<PageResult<RoleVO>> page(@RequestParam(defaultValue = "1") long page,
                                      @RequestParam(defaultValue = "20") long pageSize,
                                      @RequestParam(required = false) String keyword) {
        return R.ok(systemRoleService.page(page, pageSize, keyword));
    }

    @Operation(summary = "菜单树（勾选用）")
    @GetMapping("/menu-tree")
    public R<List<MenuTreeVO>> menuTree() {
        return R.ok(systemRoleService.menuTree());
    }

    @Operation(summary = "角色详情（含已勾选菜单）")
    @GetMapping("/{id}")
    public R<RoleVO> get(@PathVariable Long id) {
        return R.ok(systemRoleService.getById(id));
    }

    @Operation(summary = "角色新增或更新")
    @PostMapping
    public R<RoleVO> save(@Valid @RequestBody RoleSaveDTO dto) {
        return R.ok(systemRoleService.save(dto));
    }

    @Operation(summary = "角色删除")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        systemRoleService.delete(id);
        return R.ok();
    }
}
