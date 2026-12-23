package com.jinxu.mes.controller;

import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.crypto.digest.BCrypt;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.jinxu.mes.common.exception.BizException;
import com.jinxu.mes.common.exception.ErrorMsg;
import com.jinxu.mes.common.result.R;
import com.jinxu.mes.dto.LoginDTO;
import com.jinxu.mes.entity.*;
import com.jinxu.mes.mapper.*;
import com.jinxu.mes.service.LoginAttemptService;
import com.jinxu.mes.service.MenuQueryService;
import com.jinxu.mes.tenant.TenantContext;
import com.jinxu.mes.vo.HealthVO;
import com.jinxu.mes.vo.LoginVO;
import com.jinxu.mes.vo.MenuVO;
import com.jinxu.mes.vo.ProfileVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 鉴权 / 登录 / 菜单接口
 */
@Slf4j
@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final UserMapper userMapper;
    private final TenantMapper tenantMapper;
    private final MenuQueryService menuQueryService;
    private final LoginAttemptService loginAttemptService;

    /**
     * 登录
     * POST /api/auth/login
     */
    @PostMapping("/login")
    public R<LoginVO> login(@Valid @RequestBody LoginDTO dto) {
        // 防暴力破解：失败次数过多的账号直接拒绝
        if (loginAttemptService.isLocked(dto.getTenantCode(), dto.getUsername())) {
            throw new BizException(R.TOO_MANY_REQUESTS, ErrorMsg.loginLocked(loginAttemptService.lockMinutes()));
        }

        // 校验租户
        TenantDO tenant = tenantMapper.selectOne(
                new QueryWrapper<TenantDO>().eq("tenant_code", dto.getTenantCode())
        );
        if (tenant == null) {
            loginAttemptService.recordFailure(dto.getTenantCode(), dto.getUsername());
            throw new BizException(ErrorMsg.TENANT_NOT_FOUND);
        }
        if (tenant.getStatus() != 1) {
            throw new BizException(ErrorMsg.TENANT_FROZEN);
        }

        // 校验用户：登录发生在鉴权之前，此处无租户上下文，故走显式豁免多租户插件
        // 的登录专用查询，由 SQL 自身约束 tenant_id
        UserDO user = userMapper.selectByTenantAndUsername(tenant.getId(), dto.getUsername());
        if (user == null) {
            loginAttemptService.recordFailure(dto.getTenantCode(), dto.getUsername());
            throw new BizException(ErrorMsg.LOGIN_FAILED);
        }
        if (user.getStatus() != 1) {
            throw new BizException(ErrorMsg.USER_DISABLED);
        }

        // 校验密码：仅接受 BCrypt 存储（$2a$/$2b$ ...），不再回退明文比对。
        // 存储值缺失或非合法 BCrypt 时一律视为校验失败，绝不退化为明文相等比较。
        String stored = user.getPasswordHash();
        boolean passwordOk = false;
        if (dto.getPassword() != null && stored != null) {
            try {
                passwordOk = BCrypt.checkpw(dto.getPassword(), stored);
            } catch (Exception ignored) {
                passwordOk = false;
            }
        }
        if (!passwordOk) {
            loginAttemptService.recordFailure(dto.getTenantCode(), dto.getUsername());
            throw new BizException(ErrorMsg.LOGIN_FAILED);
        }

        // Sa-Token 登录
        StpUtil.login(user.getId());
        loginAttemptService.reset(dto.getTenantCode(), dto.getUsername());
        StpUtil.getSession().set("tenantId", tenant.getId());
        StpUtil.getSession().set("tenantCode", tenant.getTenantCode());
        StpUtil.getSession().set("industryPackage", tenant.getIndustryPackage());
        StpUtil.getSession().set("saasMode", tenant.getSaasMode());

        // 构造返回
        LoginVO vo = new LoginVO();
        vo.setToken(StpUtil.getTokenValue());
        vo.setUserId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setRealName(user.getRealName());
        vo.setRoleType(user.getRoleType());
        vo.setTenantId(tenant.getId());
        vo.setTenantCode(tenant.getTenantCode());
        vo.setTenantName(tenant.getTenantName());
        vo.setIndustryPackage(tenant.getIndustryPackage());
        vo.setSaasMode(tenant.getSaasMode());

        log.info("用户登录: tenant={}, user={}", tenant.getTenantCode(), user.getUsername());
        return R.ok(vo);
    }

    /**
     * 退出
     */
    @PostMapping("/logout")
    public R<Void> logout() {
        StpUtil.logout();
        return R.ok();
    }

    /**
     * 获取当前用户信息（含菜单）
     * GET /api/auth/profile
     */
    @GetMapping("/profile")
    public R<ProfileVO> profile() {
        Long userId = StpUtil.getLoginIdAsLong();
        UserDO user = userMapper.selectById(userId);
        TenantDO tenant = tenantMapper.selectById(TenantContext.getTenantId());

        ProfileVO.UserInfo userInfo = new ProfileVO.UserInfo();
        userInfo.setId(user.getId());
        userInfo.setUsername(user.getUsername());
        userInfo.setRealName(user.getRealName());
        userInfo.setPhone(user.getPhone());
        userInfo.setRoleType(user.getRoleType());

        ProfileVO.TenantInfo tenantInfo = new ProfileVO.TenantInfo();
        tenantInfo.setId(tenant.getId());
        tenantInfo.setCode(tenant.getTenantCode());
        tenantInfo.setName(tenant.getTenantName());
        tenantInfo.setIndustryPackage(tenant.getIndustryPackage());
        tenantInfo.setSaasMode(tenant.getSaasMode());

        ProfileVO vo = new ProfileVO();
        vo.setUser(userInfo);
        vo.setTenant(tenantInfo);
        vo.setMenus(listMenusForCurrentUser());
        return R.ok(vo);
    }

    /**
     * 获取当前登录用户的菜单树（按角色授权过滤）
     * GET /api/auth/menus
     */
    @GetMapping("/menus")
    public R<List<MenuVO>> menus() {
        return R.ok(listMenusForCurrentUser());
    }

    /** 当前登录用户可见菜单树（按角色过滤，父菜单自动补齐） */
    private List<MenuVO> listMenusForCurrentUser() {
        List<MenuDO> visible = menuQueryService.listVisibleMenus(StpUtil.getLoginIdAsLong());
        return buildMenuTree(visible, 0L);
    }

    private List<MenuVO> buildMenuTree(List<MenuDO> all, Long parentId) {
        return all.stream()
                .filter(m -> Objects.equals(m.getParentId(), parentId))
                .map(m -> {
                    MenuVO vo = new MenuVO();
                    vo.setId(m.getId());
                    vo.setMenuCode(m.getMenuCode());
                    vo.setMenuName(m.getMenuName());
                    vo.setRoutePath(m.getRoutePath());
                    vo.setComponentPath(m.getComponentPath());
                    vo.setIcon(m.getIcon());
                    vo.setSortOrder(m.getSortOrder());
                    vo.setFeatureCode(m.getFeatureCode());
                    vo.setChildren(buildMenuTree(all, m.getId()));
                    return vo;
                })
                .sorted(Comparator.comparing(MenuVO::getSortOrder))
                .collect(Collectors.toList());
    }

    /**
     * 健康检查（Docker 用）
     */
    @GetMapping("/health")
    public R<HealthVO> health() {
        HealthVO vo = new HealthVO();
        vo.setStatus("UP");
        vo.setSaasMode(System.getProperty("SAAS_MODE", "false"));
        vo.setTime(System.currentTimeMillis());
        return R.ok(vo);
    }
}
