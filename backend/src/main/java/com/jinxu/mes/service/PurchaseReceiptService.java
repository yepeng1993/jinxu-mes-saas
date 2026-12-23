package com.jinxu.mes.service;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jinxu.mes.assembler.PurchaseReceiptAssembler;
import com.jinxu.mes.common.exception.BizException;
import com.jinxu.mes.common.exception.NotFoundException;
import com.jinxu.mes.common.exception.ErrorMsg;
import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.dto.PurchaseReceiptSaveDTO;
import com.jinxu.mes.entity.PurchaseReceiptDO;
import com.jinxu.mes.entity.PurchaseReceiptItemDO;
import com.jinxu.mes.enums.FlowActionEnum;
import com.jinxu.mes.enums.FlowBizTypeEnum;
import com.jinxu.mes.mapper.PurchaseReceiptItemMapper;
import com.jinxu.mes.mapper.PurchaseReceiptMapper;
import com.jinxu.mes.tenant.TenantContext;
import com.jinxu.mes.vo.PurchaseReceiptVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * 采购入库服务（单据头 + 明细行 主子单 CRUD）
 * <p>t_purchase_receipt 有 is_deleted，删除为逻辑删除；明细物理删除；租户隔离由 tenant_id 保证。</p>
 */
@Service
@RequiredArgsConstructor
public class PurchaseReceiptService {

    /** 资源名（用于统一文案） */
    private static final String RESOURCE = "采购入库单";
    /** 编号列名 */
    private static final String CODE_COLUMN = "receipt_no";

    private final PurchaseReceiptMapper purchaseReceiptMapper;
    private final PurchaseReceiptItemMapper purchaseReceiptItemMapper;
    private final PurchaseReceiptAssembler purchaseReceiptAssembler;
    private final FlowLogService flowLogService;

    /**
     * 分页查询（支持编号模糊 + 状态精确筛选）
     */
    public PageResult<PurchaseReceiptVO> page(long page, long pageSize, String keyword, Integer status) {
        QueryWrapper<PurchaseReceiptDO> qw = new QueryWrapper<>();
        // 多租户隔离
        qw.eq("tenant_id", TenantContext.getTenantId());
        if (keyword != null && !keyword.isBlank()) {
            qw.like(CODE_COLUMN, keyword);
        }
        if (status != null) {
            qw.eq("status", status);
        }
        qw.orderByDesc("id");
        Page<PurchaseReceiptDO> p = purchaseReceiptMapper.selectPage(Page.of(page, pageSize), qw);
        List<PurchaseReceiptVO> vos = new ArrayList<>();
        for (PurchaseReceiptDO po : p.getRecords()) {
            vos.add(purchaseReceiptAssembler.toVO(po, null));
        }
        return PageResult.of(vos, p.getTotal(), page, pageSize);
    }

    /**
     * 详情（含明细），跨租户按不存在处理
     */
    public PurchaseReceiptVO getById(Long id) {
        PurchaseReceiptDO po = getOwned(id);
        return purchaseReceiptAssembler.toVO(po, listItems(id));
    }

    /**
     * 保存（id 为空=新增；否则=更新）
     */
    @Transactional
    public PurchaseReceiptVO save(PurchaseReceiptSaveDTO dto) {
        Long tenantId = TenantContext.getTenantId();
        PurchaseReceiptDO po = purchaseReceiptAssembler.toDO(dto);
        List<PurchaseReceiptItemDO> items = purchaseReceiptAssembler.toItemDOList(dto.getItems());

        // 是否新增：id 为空视为新建，用于区分操作日志动作
        boolean isNew = po.getId() == null;
        // 变更前状态：更新时取原单据状态，新增为 null
        Integer fromStatus = null;
        if (isNew) {
            checkCodeUnique(tenantId, po.getReceiptNo(), null);
            po.setTenantId(tenantId);
            if (po.getStatus() == null) {
                // 入库单默认有效（已入库）
                po.setStatus(2);
            }
            po.setCreatedBy(currentUserId());
            purchaseReceiptMapper.insert(po);
            insertItems(po.getId(), items);
        } else {
            PurchaseReceiptDO exist = getOwned(po.getId());
            fromStatus = exist.getStatus();
            checkCodeUnique(tenantId, po.getReceiptNo(), po.getId());
            po.setTenantId(exist.getTenantId());
            purchaseReceiptMapper.updateById(po);
            // 明细表无 is_deleted，物理删除旧明细后重插
            purchaseReceiptItemMapper.delete(new QueryWrapper<PurchaseReceiptItemDO>().eq("receipt_id", po.getId()));
            insertItems(po.getId(), items);
        }
        // 单据操作日志：落库成功后记录，与业务同事务
        flowLogService.recordStatus(FlowBizTypeEnum.PURCHASE_RECEIPT, po.getId(), po.getReceiptNo(),
                isNew ? FlowActionEnum.CREATE : FlowActionEnum.UPDATE,
                fromStatus, po.getStatus() == null ? fromStatus : po.getStatus());
        return getById(po.getId());
    }

    /**
     * 删除（逻辑删除单据头 + 物理删除明细）
     */
    @Transactional
    public void delete(Long id) {
        PurchaseReceiptDO exist = getOwned(id);
        purchaseReceiptMapper.deleteById(id);
        purchaseReceiptItemMapper.delete(new QueryWrapper<PurchaseReceiptItemDO>().eq("receipt_id", id));
        // 单据操作日志：删除落库成功后记录，与业务同事务
        flowLogService.recordStatus(FlowBizTypeEnum.PURCHASE_RECEIPT, id, exist.getReceiptNo(),
                FlowActionEnum.DELETE, exist.getStatus(), null);
    }

    // ==================== 私有方法 ====================

    /** 查询明细（按 id 升序） */
    private List<PurchaseReceiptItemDO> listItems(Long receiptId) {
        return purchaseReceiptItemMapper.selectList(new QueryWrapper<PurchaseReceiptItemDO>()
                .eq("receipt_id", receiptId).orderByAsc("id"));
    }

    /** 批量写入明细 */
    private void insertItems(Long receiptId, List<PurchaseReceiptItemDO> items) {
        for (PurchaseReceiptItemDO it : items) {
            it.setId(null);
            it.setReceiptId(receiptId);
            purchaseReceiptItemMapper.insert(it);
        }
    }

    /** 按主键查询并校验租户归属，跨租户按不存在处理 */
    private PurchaseReceiptDO getOwned(Long id) {
        PurchaseReceiptDO po = purchaseReceiptMapper.selectById(id);
        if (po == null || !TenantContext.getTenantId().equals(po.getTenantId())) {
            throw new NotFoundException(ErrorMsg.basicNotFound(RESOURCE));
        }
        return po;
    }

    /** 校验同租户内编号唯一（更新时排除自身） */
    private void checkCodeUnique(Long tenantId, String code, Long selfId) {
        QueryWrapper<PurchaseReceiptDO> qw = new QueryWrapper<>();
        qw.eq("tenant_id", tenantId).eq(CODE_COLUMN, code);
        if (selfId != null) {
            qw.ne("id", selfId);
        }
        if (purchaseReceiptMapper.selectCount(qw) > 0) {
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
