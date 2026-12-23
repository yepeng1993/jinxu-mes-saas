package com.jinxu.mes.service;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jinxu.mes.entity.FlowLogDO;
import com.jinxu.mes.entity.UserDO;
import com.jinxu.mes.enums.FlowActionEnum;
import com.jinxu.mes.enums.FlowBizTypeEnum;
import com.jinxu.mes.enums.FlowOperatorTypeEnum;
import com.jinxu.mes.mapper.FlowLogMapper;
import com.jinxu.mes.mapper.UserMapper;
import com.jinxu.mes.tenant.TenantContext;
import com.jinxu.mes.vo.FlowLogVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 单据操作日志服务。
 *
 * <p>统一入口：所有业务单据的状态变更与关键动作均通过本服务落日志，
 * 保证「谁、何时、对哪张单、做了什么、状态从什么变成什么」口径一致。</p>
 *
 * <p><b>约定</b>：日志表只增不改不删，本服务不提供任何修改/删除方法；
 * 写入必须与业务操作处于同一事务，业务成功则日志必然成功。</p>
 *
 * @author jinxu
 */
@Service
@RequiredArgsConstructor
public class FlowLogService {

    /** 动作说明最大长度，对应 t_flow_log.content */
    private static final int CONTENT_MAX_LEN = 512;

    /** 单据编号最大长度，对应 t_flow_log.biz_no */
    private static final int BIZ_NO_MAX_LEN = 64;

    /** 状态码最大长度，对应 t_flow_log.from_status / to_status */
    private static final int STATUS_MAX_LEN = 32;

    /** 系统操作时展示的操作人名称 */
    private static final String SYSTEM_OPERATOR_NAME = "系统";

    /** 操作人已删除/查不到时的兜底展示名 */
    private static final String UNKNOWN_OPERATOR_NAME = "未知用户";

    private final FlowLogMapper flowLogMapper;

    private final UserMapper userMapper;

    /**
     * 记录状态变更（不带说明）。
     *
     * @param bizType    单据类型
     * @param bizId      单据ID
     * @param bizNo      单据编号
     * @param action     动作
     * @param fromStatus 变更前状态码
     * @param toStatus   变更后状态码
     */
    public void recordStatus(FlowBizTypeEnum bizType, Long bizId, String bizNo,
                             FlowActionEnum action, Object fromStatus, Object toStatus) {
        recordStatus(bizType, bizId, bizNo, action, fromStatus, toStatus, null);
    }

    /**
     * 记录状态变更（带说明）。
     *
     * @param bizType    单据类型
     * @param bizId      单据ID
     * @param bizNo      单据编号
     * @param action     动作
     * @param fromStatus 变更前状态码
     * @param toStatus   变更后状态码
     * @param content    动作说明，可为空
     */
    public void recordStatus(FlowBizTypeEnum bizType, Long bizId, String bizNo,
                             FlowActionEnum action, Object fromStatus, Object toStatus, String content) {
        doRecord(bizType, bizId, bizNo, action, content, fromStatus, toStatus, false);
    }

    /**
     * 记录关键动作（不涉及状态变更，如报工、一键生成工单、费用分摊）。
     *
     * @param bizType 单据类型
     * @param bizId   单据ID
     * @param bizNo   单据编号
     * @param action  动作
     * @param content 动作说明
     */
    public void recordAction(FlowBizTypeEnum bizType, Long bizId, String bizNo,
                            FlowActionEnum action, String content) {
        doRecord(bizType, bizId, bizNo, action, content, null, null, false);
    }

    /**
     * 记录系统自动触发的状态变更。
     *
     * <p>用于业务联动产生的变更（如工单完工后自动生成余料台账），
     * 与人工操作区分，操作人记为「系统」。</p>
     *
     * @param bizType    单据类型
     * @param bizId      单据ID
     * @param bizNo      单据编号
     * @param action     动作
     * @param fromStatus 变更前状态码
     * @param toStatus   变更后状态码
     * @param content    动作说明，可为空
     */
    public void recordSystemStatus(FlowBizTypeEnum bizType, Long bizId, String bizNo,
                                   FlowActionEnum action, Object fromStatus, Object toStatus, String content) {
        doRecord(bizType, bizId, bizNo, action, content, fromStatus, toStatus, true);
    }

    /**
     * 记录系统自动触发的关键动作（不涉及状态变更）。
     *
     * @param bizType 单据类型
     * @param bizId   单据ID
     * @param bizNo   单据编号
     * @param action  动作
     * @param content 动作说明
     */
    public void recordSystemAction(FlowBizTypeEnum bizType, Long bizId, String bizNo,
                                   FlowActionEnum action, String content) {
        doRecord(bizType, bizId, bizNo, action, content, null, null, true);
    }

    /**
     * 查询指定单据的操作日志时间线，按操作时间正序（最早在前）。
     *
     * @param bizType 单据类型编码
     * @param bizId   单据ID
     * @return 操作日志列表
     */
    public List<FlowLogVO> listByBiz(String bizType, Long bizId) {
        LambdaQueryWrapper<FlowLogDO> wrapper = new LambdaQueryWrapper<FlowLogDO>()
                .eq(FlowLogDO::getTenantId, TenantContext.getTenantId())
                .eq(FlowLogDO::getBizType, bizType)
                .eq(FlowLogDO::getBizId, bizId)
                .orderByAsc(FlowLogDO::getCreatedAt)
                .orderByAsc(FlowLogDO::getId);
        List<FlowLogDO> rows = flowLogMapper.selectList(wrapper);

        List<FlowLogVO> result = new ArrayList<>(rows.size());
        for (FlowLogDO row : rows) {
            result.add(toVO(row));
        }
        return result;
    }

    /**
     * 落库一条日志。租户、时间、逻辑删除标记由 MyBatis-Plus 自动填充。
     *
     * @param systemOp 是否系统自动触发，{@code true} 时强制记为系统操作
     */
    private void doRecord(FlowBizTypeEnum bizType, Long bizId, String bizNo, FlowActionEnum action,
                          String content, Object fromStatus, Object toStatus, boolean systemOp) {
        FlowLogDO log = new FlowLogDO();
        log.setBizType(bizType.getCode());
        log.setBizId(bizId);
        log.setBizNo(truncate(bizNo, BIZ_NO_MAX_LEN));
        log.setAction(action.getCode());
        log.setContent(truncate(content, CONTENT_MAX_LEN));
        log.setFromStatus(truncate(toStatusText(fromStatus), STATUS_MAX_LEN));
        log.setToStatus(truncate(toStatusText(toStatus), STATUS_MAX_LEN));
        fillOperator(log, systemOp);
        flowLogMapper.insert(log);
    }

    /**
     * 填充操作人信息。未登录或系统自动触发时记为系统操作。
     *
     * @param log      待填充的日志实体
     * @param systemOp 是否系统自动触发
     */
    private void fillOperator(FlowLogDO log, boolean systemOp) {
        Long operatorId = systemOp ? null : currentUserId();
        log.setOperatorId(operatorId);
        if (operatorId == null) {
            log.setOperatorType(FlowOperatorTypeEnum.SYSTEM.getCode());
            log.setOperatorName(SYSTEM_OPERATOR_NAME);
            return;
        }
        log.setOperatorType(FlowOperatorTypeEnum.USER.getCode());
        UserDO user = userMapper.selectById(operatorId);
        if (user == null) {
            log.setOperatorName(UNKNOWN_OPERATOR_NAME);
            return;
        }
        boolean hasRealName = user.getRealName() != null && !user.getRealName().isEmpty();
        log.setOperatorName(hasRealName ? user.getRealName() : user.getUsername());
    }

    /**
     * 取当前登录用户ID。
     *
     * @return 用户ID；未登录或非法登录态返回 {@code null}
     */
    private Long currentUserId() {
        Object loginId = StpUtil.getLoginIdDefaultNull();
        if (loginId == null) {
            return null;
        }
        try {
            return Long.valueOf(loginId.toString());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * 实体 → 视图对象，同时翻译动作名称与操作来源名称。
     */
    private FlowLogVO toVO(FlowLogDO row) {
        FlowLogVO vo = new FlowLogVO();
        vo.setId(row.getId());
        vo.setAction(row.getAction());
        FlowActionEnum action = FlowActionEnum.of(row.getAction());
        vo.setActionName(action == null ? row.getAction() : action.getDesc());
        vo.setContent(row.getContent());
        vo.setFromStatus(row.getFromStatus());
        vo.setToStatus(row.getToStatus());
        vo.setOperatorId(row.getOperatorId());
        vo.setOperatorName(row.getOperatorName());
        vo.setOperatorType(row.getOperatorType());
        FlowOperatorTypeEnum operatorType = FlowOperatorTypeEnum.of(row.getOperatorType());
        vo.setOperatorTypeName(operatorType == null ? null : operatorType.getDesc());
        vo.setCreatedAt(row.getCreatedAt());
        return vo;
    }

    /**
     * 状态码转字符串，兼容 Integer 等类型。
     */
    private static String toStatusText(Object status) {
        return status == null ? null : String.valueOf(status);
    }

    /**
     * 超长截断，防止审计日志写入失败影响主业务。
     */
    private static String truncate(String text, int maxLen) {
        if (text == null || text.length() <= maxLen) {
            return text;
        }
        return text.substring(0, maxLen);
    }
}
