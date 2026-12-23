package com.jinxu.mes.controller;

import cn.dev33.satoken.annotation.SaCheckRole;
import cn.dev33.satoken.annotation.SaMode;
import com.jinxu.mes.common.result.R;
import com.jinxu.mes.dto.FeatureToggleDTO;
import com.jinxu.mes.service.SystemPackageService;
import com.jinxu.mes.vo.IndustryPackageVO;
import com.jinxu.mes.vo.TenantFeatureVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 系统 - 行业包配置接口
 */
@Tag(name = "系统-行业包配置", description = "行业包及租户功能开关")
// 行业包配置为平台/租户级高权限操作，仅 ADMIN / BOSS 可访问（OR 模式：具备其一即可）
@SaCheckRole(value = {"ADMIN", "BOSS"}, mode = SaMode.OR)
@RestController
@RequestMapping("/system/package")
@RequiredArgsConstructor
public class SystemPackageController {

    private final SystemPackageService systemPackageService;

    @Operation(summary = "行业包列表")
    @GetMapping("/list")
    public R<List<IndustryPackageVO>> list() {
        return R.ok(systemPackageService.list());
    }

    @Operation(summary = "当前租户功能开关列表")
    @GetMapping("/features")
    public R<List<TenantFeatureVO>> features() {
        return R.ok(systemPackageService.features());
    }

    @Operation(summary = "启停功能")
    @PostMapping("/toggle")
    public R<Void> toggle(@Valid @RequestBody FeatureToggleDTO dto) {
        systemPackageService.toggle(dto);
        return R.ok();
    }
}
