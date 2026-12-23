package com.jinxu.mes.service;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jinxu.mes.assembler.DeliveryNoteAssembler;
import com.jinxu.mes.common.exception.BizException;
import com.jinxu.mes.common.exception.NotFoundException;
import com.jinxu.mes.common.exception.ErrorMsg;
import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.dto.DeliveryNoteSaveDTO;
import com.jinxu.mes.entity.DeliveryNoteDO;
import com.jinxu.mes.entity.DeliveryNoteItemDO;
import com.jinxu.mes.enums.FlowActionEnum;
import com.jinxu.mes.enums.FlowBizTypeEnum;
import com.jinxu.mes.mapper.DeliveryNoteItemMapper;
import com.jinxu.mes.mapper.DeliveryNoteMapper;
import com.jinxu.mes.tenant.TenantContext;
import com.jinxu.mes.vo.DeliveryNoteVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * 送货单服务（单据头 + 明细行 主子单 CRUD）
 * <p>t_delivery_note 无 is_deleted，删除为物理删除；租户隔离由 tenant_id 保证。</p>
 */
@Service
@RequiredArgsConstructor
public class DeliveryNoteService {

    /** 资源名（用于统一文案） */
    private static final String RESOURCE = "送货单";
    /** 编号列名 */
    private static final String CODE_COLUMN = "note_no";

    private final DeliveryNoteMapper deliveryNoteMapper;
    private final DeliveryNoteItemMapper deliveryNoteItemMapper;
    private final DeliveryNoteAssembler deliveryNoteAssembler;
    private final FlowLogService flowLogService;

    /**
     * 分页查询（支持编号模糊 + 状态精确筛选）
     */
    public PageResult<DeliveryNoteVO> page(long page, long pageSize, String keyword, Integer status) {
        QueryWrapper<DeliveryNoteDO> qw = new QueryWrapper<>();
        // 多租户隔离
        qw.eq("tenant_id", TenantContext.getTenantId());
        if (keyword != null && !keyword.isBlank()) {
            qw.like(CODE_COLUMN, keyword);
        }
        if (status != null) {
            qw.eq("status", status);
        }
        qw.orderByDesc("id");
        Page<DeliveryNoteDO> p = deliveryNoteMapper.selectPage(Page.of(page, pageSize), qw);
        List<DeliveryNoteVO> vos = new ArrayList<>();
        for (DeliveryNoteDO po : p.getRecords()) {
            vos.add(deliveryNoteAssembler.toVO(po, null));
        }
        return PageResult.of(vos, p.getTotal(), page, pageSize);
    }

    /**
     * 详情（含明细），跨租户按不存在处理
     */
    public DeliveryNoteVO getById(Long id) {
        DeliveryNoteDO po = getOwned(id);
        return deliveryNoteAssembler.toVO(po, listItems(id));
    }

    /**
     * 保存（id 为空=新增；否则=更新）
     */
    @Transactional
    public DeliveryNoteVO save(DeliveryNoteSaveDTO dto) {
        Long tenantId = TenantContext.getTenantId();
        DeliveryNoteDO po = deliveryNoteAssembler.toDO(dto);
        List<DeliveryNoteItemDO> items = deliveryNoteAssembler.toItemDOList(dto.getItems());

        // 是否新增：id 为空视为新建，用于区分操作日志动作
        boolean isNew = po.getId() == null;
        // 变更前状态：更新时取原单据状态，新增为 null
        Integer fromStatus = null;
        if (isNew) {
            checkCodeUnique(tenantId, po.getNoteNo(), null);
            po.setTenantId(tenantId);
            if (po.getStatus() == null) {
                po.setStatus(1);
            }
            po.setCreatedBy(currentUserId());
            deliveryNoteMapper.insert(po);
            insertItems(po.getId(), items);
        } else {
            DeliveryNoteDO exist = getOwned(po.getId());
            fromStatus = exist.getStatus();
            checkCodeUnique(tenantId, po.getNoteNo(), po.getId());
            po.setTenantId(exist.getTenantId());
            deliveryNoteMapper.updateById(po);
            deliveryNoteItemMapper.delete(new QueryWrapper<DeliveryNoteItemDO>().eq("note_id", po.getId()));
            insertItems(po.getId(), items);
        }
        // 单据操作日志：送货单状态仅随保存写入，故只记新建/修改，与业务同事务
        flowLogService.recordStatus(FlowBizTypeEnum.DELIVERY_NOTE, po.getId(), po.getNoteNo(),
                isNew ? FlowActionEnum.CREATE : FlowActionEnum.UPDATE,
                fromStatus, po.getStatus() == null ? fromStatus : po.getStatus());
        return getById(po.getId());
    }

    /**
     * 删除（单据头 + 明细均为物理删除）
     */
    @Transactional
    public void delete(Long id) {
        DeliveryNoteDO exist = getOwned(id);
        deliveryNoteMapper.deleteById(id);
        deliveryNoteItemMapper.delete(new QueryWrapper<DeliveryNoteItemDO>().eq("note_id", id));
        // 单据操作日志：删除落库成功后记录，与业务同事务
        flowLogService.recordStatus(FlowBizTypeEnum.DELIVERY_NOTE, id, exist.getNoteNo(),
                FlowActionEnum.DELETE, exist.getStatus(), null);
    }

    // ==================== 私有方法 ====================

    /** 查询明细（按 id 升序） */
    private List<DeliveryNoteItemDO> listItems(Long noteId) {
        return deliveryNoteItemMapper.selectList(new QueryWrapper<DeliveryNoteItemDO>()
                .eq("note_id", noteId).orderByAsc("id"));
    }

    /** 批量写入明细 */
    private void insertItems(Long noteId, List<DeliveryNoteItemDO> items) {
        for (DeliveryNoteItemDO it : items) {
            it.setId(null);
            it.setNoteId(noteId);
            deliveryNoteItemMapper.insert(it);
        }
    }

    /** 按主键查询并校验租户归属，跨租户按不存在处理 */
    private DeliveryNoteDO getOwned(Long id) {
        DeliveryNoteDO po = deliveryNoteMapper.selectById(id);
        if (po == null || !TenantContext.getTenantId().equals(po.getTenantId())) {
            throw new NotFoundException(ErrorMsg.basicNotFound(RESOURCE));
        }
        return po;
    }

    /** 校验同租户内编号唯一（更新时排除自身） */
    private void checkCodeUnique(Long tenantId, String code, Long selfId) {
        QueryWrapper<DeliveryNoteDO> qw = new QueryWrapper<>();
        qw.eq("tenant_id", tenantId).eq(CODE_COLUMN, code);
        if (selfId != null) {
            qw.ne("id", selfId);
        }
        if (deliveryNoteMapper.selectCount(qw) > 0) {
            throw new BizException(400, ErrorMsg.basicCodeExists(RESOURCE, code));
        }
    }

    /** 当前登录用户ID（未登录返回 null） */
    private Long currentUserId() {
        try {
            return StpUtil.getLoginIdAsLong();
        } catch (Exception e) {
            return null;
        }
    }
}
