package com.jinxu.mes.service;

import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.crypto.digest.BCrypt;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jinxu.mes.assembler.UserAssembler;
import com.jinxu.mes.common.exception.BizException;
import com.jinxu.mes.common.exception.NotFoundException;
import com.jinxu.mes.common.exception.ErrorMsg;
import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.dto.UserSaveDTO;
import com.jinxu.mes.entity.UserDO;
import com.jinxu.mes.entity.UserRoleDO;
import com.jinxu.mes.enums.FlowActionEnum;
import com.jinxu.mes.enums.FlowBizTypeEnum;
import com.jinxu.mes.mapper.UserMapper;
import com.jinxu.mes.mapper.UserRoleMapper;
import com.jinxu.mes.tenant.TenantContext;
import com.jinxu.mes.vo.UserVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 用户管理服务
 * <p>密码统一以 BCrypt 哈希存储于 t_user.password_hash，与登录侧 {@code AuthController}
 * 的 {@code BCrypt.checkpw} 校验保持一致（登录已禁止明文回退，写入侧必须哈希）。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SystemUserService {

    /** 资源名称（错误文案用） */
    private static final String RESOURCE_NAME = "用户";
    /** 状态：正常 */
    private static final int STATUS_ENABLED = 1;

    private final UserMapper userMapper;
    private final UserRoleMapper userRoleMapper;
    private final UserAssembler userAssembler;
    private final FlowLogService flowLogService;

    /** 分页查询（按登录名/姓名模糊匹配，租户隔离，id 倒序） */
    public PageResult<UserVO> page(long page, long pageSize, String keyword) {
        QueryWrapper<UserDO> qw = new QueryWrapper<>();
        qw.eq("tenant_id", TenantContext.getTenantId());
        if (keyword != null && !keyword.isBlank()) {
            qw.and(w -> w.like("username", keyword).or().like("real_name", keyword));
        }
        qw.orderByDesc("id");
        Page<UserDO> p = userMapper.selectPage(Page.of(page, pageSize), qw);
        return PageResult.of(userAssembler.toUserVOList(p.getRecords()), p.getTotal(), page, pageSize);
    }

    /** 详情（跨租户不可见） */
    public UserVO getById(Long id) {
        return userAssembler.toUserVO(requireTenantUser(id));
    }

    /** 新增或更新（登录名同租户内唯一） */
    @Transactional
    public UserVO save(UserSaveDTO dto) {
        UserDO entity = userAssembler.toUserDO(dto);
        Long tenantId = TenantContext.getTenantId();
        // 是否新增：id 为空视为新建；变更前状态用于日志
        boolean isNew = entity.getId() == null;
        Integer fromStatus = null;
        if (isNew) {
            if (dto.getPassword() == null || dto.getPassword().isBlank()) {
                throw new BizException(ErrorMsg.PASSWORD_REQUIRED);
            }
            Long exist = userMapper.selectCount(new QueryWrapper<UserDO>()
                    .eq("tenant_id", tenantId)
                    .eq("username", entity.getUsername()));
            if (exist > 0) {
                throw new BizException(400, ErrorMsg.basicCodeExists(RESOURCE_NAME, entity.getUsername()));
            }
            entity.setPasswordHash(BCrypt.hashpw(dto.getPassword()));
            if (entity.getStatus() == null) {
                entity.setStatus(STATUS_ENABLED);
            }
            userMapper.insert(entity);
        } else {
            UserDO current = requireTenantUser(entity.getId());
            fromStatus = current.getStatus();
            // 更新时密码留空表示不改；改了则哈希后覆盖
            if (dto.getPassword() != null && !dto.getPassword().isBlank()) {
                entity.setPasswordHash(BCrypt.hashpw(dto.getPassword()));
            }
            if (entity.getStatus() == null) {
                entity.setStatus(current.getStatus());
            }
            userMapper.updateById(entity);
        }
        // 单据操作日志：落库成功后记录，与业务同事务；状态变更区分启用/禁用（bizNo 用登录名）
        FlowActionEnum action;
        if (isNew) {
            action = FlowActionEnum.CREATE;
        } else if (entity.getStatus() != null && !entity.getStatus().equals(fromStatus)) {
            // 状态发生变更：1 启用，其余视为禁用
            action = Integer.valueOf(STATUS_ENABLED).equals(entity.getStatus())
                    ? FlowActionEnum.ENABLE : FlowActionEnum.DISABLE;
        } else {
            action = FlowActionEnum.UPDATE;
        }
        flowLogService.recordStatus(FlowBizTypeEnum.SYS_USER, entity.getId(), entity.getUsername(),
                action, fromStatus, entity.getStatus() == null ? fromStatus : entity.getStatus());
        // 禁用用户（status 置为非 1）后踢出会话：旧 token 立即失效
        if (!Integer.valueOf(STATUS_ENABLED).equals(entity.getStatus())) {
            kickout(entity.getId());
        }
        return userAssembler.toUserVO(entity);
    }

    /** 重置密码（BCrypt 哈希后写入，与登录校验口径一致） */
    @Transactional
    public void resetPassword(Long id, String password) {
        UserDO current = requireTenantUser(id);
        UserDO update = new UserDO();
        update.setId(id);
        update.setPasswordHash(BCrypt.hashpw(password));
        userMapper.updateById(update);
        // 单据操作日志：重置密码属敏感操作，必须留痕（不含密码明文，bizNo 用登录名）
        flowLogService.recordAction(FlowBizTypeEnum.SYS_USER, id, current.getUsername(),
                FlowActionEnum.RESET_PASSWORD, "重置登录密码");
        // 重置密码后踢出会话：旧 token 立即失效，强制其用新密码重新登录
        kickout(id);
    }

    /** 删除（逻辑删除，被用户-角色关联引用的用户不可删除） */
    @Transactional
    public void delete(Long id) {
        UserDO current = requireTenantUser(id);
        Long refs = userRoleMapper.selectCount(new QueryWrapper<UserRoleDO>().eq("user_id", id));
        if (refs > 0) {
            throw new BizException(ErrorMsg.basicInUse(RESOURCE_NAME));
        }
        userMapper.deleteById(id);
        // 单据操作日志：删除落库成功后记录，与业务同事务（bizNo 用登录名）
        flowLogService.recordStatus(FlowBizTypeEnum.SYS_USER, id, current.getUsername(),
                FlowActionEnum.DELETE, current.getStatus(), null);
        // 删除用户后踢出会话：旧 token 立即失效
        kickout(id);
    }

    /**
     * 踢出用户会话（登录 id 即用户主键，与 {@code AuthController} 的 {@code StpUtil.login(userId)} 保持一致）。
     *
     * <p>用于重置密码 / 删除 / 禁用场景：{@code StpUtil.kickout} 后旧 token 立即失效，
     * 避免已登录会话继续以旧凭证访问。此处用 try/catch 兜底，会话清理失败不回滚
     * 已完成的事务，也不影响原有返回值。</p>
     *
     * @param userId 用户主键
     */
    private void kickout(Long userId) {
        if (userId == null) {
            return;
        }
        try {
            StpUtil.kickout(userId);
        } catch (Exception e) {
            log.warn("[Auth] 踢出用户会话失败, userId={}, err={}", userId, e.getMessage());
        }
    }

    /** 校验用户存在且属于当前租户 */
    private UserDO requireTenantUser(Long id) {
        UserDO user = userMapper.selectById(id);
        if (user == null || !TenantContext.getTenantId().equals(user.getTenantId())) {
            throw new NotFoundException(ErrorMsg.basicNotFound(RESOURCE_NAME));
        }
        return user;
    }
}
