package com.jinxu.mes.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jinxu.mes.assembler.MoldRepairAssembler;
import com.jinxu.mes.common.exception.BizException;
import com.jinxu.mes.common.exception.NotFoundException;
import com.jinxu.mes.common.exception.ErrorMsg;
import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.dto.MoldRepairSaveDTO;
import com.jinxu.mes.dto.NotifySendCmd;
import com.jinxu.mes.entity.MoldDO;
import com.jinxu.mes.entity.MoldRepairDO;
import com.jinxu.mes.enums.FlowActionEnum;
import com.jinxu.mes.enums.FlowBizTypeEnum;
import com.jinxu.mes.enums.NotifyBizTypeEnum;
import com.jinxu.mes.enums.NotifyCategoryEnum;
import com.jinxu.mes.enums.NotifyHandleStatusEnum;
import com.jinxu.mes.enums.NotifyLevelEnum;
import com.jinxu.mes.mapper.MoldMapper;
import com.jinxu.mes.mapper.MoldRepairMapper;
import com.jinxu.mes.tenant.TenantContext;
import com.jinxu.mes.vo.MoldRepairVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 修模记录服务
 */
@Service
@RequiredArgsConstructor
public class MoldRepairService {

    /** 资源名称（错误文案用） */
    private static final String RESOURCE_NAME = "修模记录";

    /** 角色编码：工程师 */
    private static final String ROLE_ENGINEER = "ENGINEER";

    /** 路由：修模记录 */
    private static final String ROUTE_MOLD_REPAIR = "/mold/repair";

    /** 去重键前缀：修模单待确认（不带日期，办结前一直挂） */
    private static final String DEDUP_MOLD_REPAIR_CONFIRM = "TODO:MOLD_REPAIR_CONFIRM:";

    private final MoldRepairMapper moldRepairMapper;
    private final MoldMapper moldMapper;
    private final MoldRepairAssembler moldRepairAssembler;
    private final FlowLogService flowLogService;
    private final NotifyService notifyService;

    /**
     * 分页查询（按维修内容模糊匹配，租户隔离，id 倒序）
     */
    public PageResult<MoldRepairVO> page(long page, long pageSize, String keyword) {
        QueryWrapper<MoldRepairDO> qw = new QueryWrapper<>();
        qw.eq("tenant_id", TenantContext.getTenantId());
        if (keyword != null && !keyword.isBlank()) {
            qw.like("repair_content", keyword);
        }
        qw.orderByDesc("id");
        Page<MoldRepairDO> p = moldRepairMapper.selectPage(Page.of(page, pageSize), qw);
        List<MoldRepairVO> list = moldRepairAssembler.toVOList(p.getRecords());
        fillMoldName(list);
        return PageResult.of(list, p.getTotal(), page, pageSize);
    }

    /**
     * 详情（跨租户不可见）
     */
    public MoldRepairVO getById(Long id) {
        MoldRepairVO vo = moldRepairAssembler.toVO(loadById(id));
        fillMoldName(List.of(vo));
        return vo;
    }

    /**
     * 新增或更新（模具必须存在）
     */
    @Transactional
    public MoldRepairVO save(MoldRepairSaveDTO dto) {
        Long tenantId = TenantContext.getTenantId();
        MoldDO mold = moldMapper.selectById(dto.getMoldId());
        if (mold == null || !tenantId.equals(mold.getTenantId())) {
            throw new NotFoundException(ErrorMsg.basicNotFound("模具"));
        }
        MoldRepairDO entity = moldRepairAssembler.toDO(dto);
        if (entity.getId() == null) {
            entity.setTenantId(tenantId);
            moldRepairMapper.insert(entity);
        } else {
            loadById(entity.getId());
            moldRepairMapper.updateById(entity);
        }
        MoldRepairDO saved = moldRepairMapper.selectById(entity.getId());
        // 修模完成（有完成时间）即需确认 → 投递待办给角色 ENGINEER
        syncConfirmTodo(saved);
        MoldRepairVO vo = moldRepairAssembler.toVO(saved);
        fillMoldName(List.of(vo));
        // 单据操作日志：修模记录无状态，用关键动作 REPAIR 记录，落库成功后与业务同事务
        flowLogService.recordAction(FlowBizTypeEnum.MOLD_REPAIR, entity.getId(), null,
                FlowActionEnum.REPAIR, entity.getId() == null ? "新增修模记录" : "修改修模记录");
        return vo;
    }

    /**
     * 删除（逻辑删除）
     */
    @Transactional
    public void delete(Long id) {
        loadById(id);
        moldRepairMapper.deleteById(id);
        // 单据操作日志：删除落库成功后记录；修模记录无单号，bizNo 传 null，与业务同事务
        flowLogService.recordAction(FlowBizTypeEnum.MOLD_REPAIR, id, null,
                FlowActionEnum.DELETE, "删除修模记录");
        // 删除修模记录视为该待确认事项办结，关闭待办
        notifyService.revoke(DEDUP_MOLD_REPAIR_CONFIRM + id);
    }

    // ========= 私有 =========

    /** 加载并校验修模记录归属租户 */
    private MoldRepairDO loadById(Long id) {
        MoldRepairDO d = moldRepairMapper.selectById(id);
        if (d == null || !TenantContext.getTenantId().equals(d.getTenantId())) {
            throw new NotFoundException(ErrorMsg.basicNotFound(RESOURCE_NAME));
        }
        return d;
    }

    /** 批量回填模具名（展示） */
    private void fillMoldName(List<MoldRepairVO> list) {
        if (list == null || list.isEmpty()) {
            return;
        }
        List<Long> moldIds = new ArrayList<>();
        for (MoldRepairVO v : list) {
            if (v != null && v.getMoldId() != null && !moldIds.contains(v.getMoldId())) {
                moldIds.add(v.getMoldId());
            }
        }
        if (moldIds.isEmpty()) {
            return;
        }
        Map<Long, String> nameMap = new LinkedHashMap<>();
        moldMapper.selectList(new QueryWrapper<MoldDO>()
                        .eq("tenant_id", TenantContext.getTenantId()).in("id", moldIds))
                .forEach(m -> nameMap.put(m.getId(), m.getMoldName()));
        for (MoldRepairVO v : list) {
            if (v != null) {
                v.setMoldName(nameMap.get(v.getMoldId()));
            }
        }
    }

    /**
     * 投递「修模单待确认」待办：修模记录已填完成时间时投递给角色 ENGINEER，P2。
     *
     * @param repair 已落库的修模记录
     */
    private void syncConfirmTodo(MoldRepairDO repair) {
        if (repair == null || repair.getDoneAt() == null) {
            return;
        }
        String title = "修模单待确认";
        String content = "修模记录（模具ID " + repair.getMoldId() + "）已完成，请确认";
        NotifySendCmd cmd = buildTodo(NotifyLevelEnum.P2, title, content,
                NotifyBizTypeEnum.MOLD_REPAIR.getCode(), repair.getId(), null,
                ROUTE_MOLD_REPAIR, DEDUP_MOLD_REPAIR_CONFIRM + repair.getId());
        notifyService.sendToRole(ROLE_ENGINEER, cmd);
    }

    /** 组装待办投递命令（分类固定 TODO，处理状态固定 PENDING，冲突合并刷新） */
    private NotifySendCmd buildTodo(NotifyLevelEnum level, String title, String content, String bizType,
                                    Long bizId, String bizNo, String route, String dedupKey) {
        return NotifySendCmd.builder()
                .category(NotifyCategoryEnum.TODO)
                .level(level)
                .title(title)
                .content(content)
                .bizType(bizType)
                .bizId(bizId)
                .bizNo(bizNo)
                .route(route)
                .dedupKey(dedupKey)
                .handleStatus(NotifyHandleStatusEnum.PENDING)
                .mergeOnConflict(true)
                .build();
    }
}
