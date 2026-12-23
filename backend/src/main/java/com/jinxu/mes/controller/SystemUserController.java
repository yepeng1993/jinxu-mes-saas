package com.jinxu.mes.controller;

import cn.dev33.satoken.annotation.SaCheckRole;
import cn.dev33.satoken.annotation.SaMode;
import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.common.result.R;
import com.jinxu.mes.dto.ResetPasswordDTO;
import com.jinxu.mes.dto.UserSaveDTO;
import com.jinxu.mes.service.SystemUserService;
import com.jinxu.mes.vo.UserVO;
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

/**
 * 系统 - 用户管理接口
 */
@Tag(name = "系统-用户管理", description = "租户内用户 CRUD")
// 用户管理为高权限操作，仅 ADMIN / BOSS 可访问（OR 模式：具备其一即可）
@SaCheckRole(value = {"ADMIN", "BOSS"}, mode = SaMode.OR)
@RestController
@RequestMapping("/system/user")
@RequiredArgsConstructor
public class SystemUserController {

    private final SystemUserService systemUserService;

    @Operation(summary = "用户分页查询")
    @GetMapping("/page")
    public R<PageResult<UserVO>> page(@RequestParam(defaultValue = "1") long page,
                                      @RequestParam(defaultValue = "20") long pageSize,
                                      @RequestParam(required = false) String keyword) {
        return R.ok(systemUserService.page(page, pageSize, keyword));
    }

    @Operation(summary = "用户详情")
    @GetMapping("/{id}")
    public R<UserVO> get(@PathVariable Long id) {
        return R.ok(systemUserService.getById(id));
    }

    @Operation(summary = "用户新增或更新")
    @PostMapping
    public R<UserVO> save(@Valid @RequestBody UserSaveDTO dto) {
        return R.ok(systemUserService.save(dto));
    }

    @Operation(summary = "重置密码")
    @PostMapping("/{id}/reset-password")
    public R<Void> resetPassword(@PathVariable Long id, @Valid @RequestBody ResetPasswordDTO dto) {
        systemUserService.resetPassword(id, dto.getPassword());
        return R.ok();
    }

    @Operation(summary = "用户删除")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        systemUserService.delete(id);
        return R.ok();
    }
}
