package com.jinxu.mes.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jinxu.mes.assembler.StockCheckAssembler;
import com.jinxu.mes.common.exception.BizException;
import com.jinxu.mes.common.exception.NotFoundException;
import com.jinxu.mes.common.exception.ErrorMsg;
import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.dto.NotifySendCmd;
import com.jinxu.mes.dto.StockCheckSaveDTO;
import com.jinxu.mes.entity.StockCheckDO;
import com.jinxu.mes.entity.StockCheckItemDO;
import com.jinxu.mes.enums.FlowActionEnum;
import com.jinxu.mes.enums.FlowBizTypeEnum;
import com.jinxu.mes.enums.NotifyBizTypeEnum;
import com.jinxu.mes.enums.NotifyCategoryEnum;
import com.jinxu.mes.enums.NotifyHandleStatusEnum;
import com.jinxu.mes.enums.NotifyLevelEnum;
import com.jinxu.mes.mapper.StockCheckItemMapper;
import com.jinxu.mes.mapper.StockCheckMapper;
import com.jinxu.mes.tenant.TenantContext;
import com.jinxu.mes.vo.StockCheckVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * 库存盘点单服务（主子单：头 + 明细整体替换）
 * 明细无 tenant_id / 逻辑删除列，随单据物理删除后重建；diff_qty 由后端计算回填
 */
@Service
@RequiredArgsConstructor
public class StockCheckService {

    /** 资源名称（错误文案用） */
    private static final String RESOURCE_NAME = "盘点单";

    /** 盘点单状态：已盘（复核完成） */
    private static final int STATUS_CHECKED = 2;

    /** 角色编码：仓库 */
    private static final String ROLE_WAREHOUSE = "WAREHOUSE";

    /** 角色编码：管理员 */
    private static final String ROLE_ADMIN = "ADMIN";

    /** 路由：库存盘点 */
    private static final String ROUTE_STOCK_CHECK = "/inventory/check";

    /** 去重键前缀：库存盘点待复核（不带日期，办结前一直挂） */
    private static final String DEDUP_STOCK_CHECK_REVIEW = "TODO:STOCK_CHECK_REVIEW:";

    private final StockCheckMapper stockCheckMapper;
    private final StockCheckItemMapper stockCheckItemMapper;
    private final StockCheckAssembler stockCheckAssembler;
    private final FlowLogService flowLogService;
    private final NotifyService notifyService;

    /**
     * 分页查询（按盘点单号模糊、状态精确，租户隔离，id 倒序）
     */
    public PageResult<StockCheckVO> page(long page, long pageSize, String keyword, Integer status) {
        QueryWrapper<StockCheckDO> qw = new QueryWrapper<>();
        qw.eq("tenant_id", TenantContext.getTenantId());
        if (keyword != null && !keyword.isBlank()) {
            qw.like("check_no", keyword);
        }
        if (status != null) {
            qw.eq("status", status);
        }
        qw.orderByDesc("id");
        Page<StockCheckDO> p = stockCheckMapper.selectPage(Page.of(page, pageSize), qw);
        return PageResult.of(stockCheckAssembler.toVOList(p.getRecords()), p.getTotal(), page, pageSize);
    }

    /**
     * 详情（含明细，跨租户不可见）
     */
    public StockCheckVO getById(Long id) {
        StockCheckDO d = stockCheckMapper.selectById(id);
        if (d == null || !TenantContext.getTenantId().equals(d.getTenantId())) {
            throw new NotFoundException(ErrorMsg.basicNotFound(RESOURCE_NAME));
        }
        return stockCheckAssembler.toVO(d, listItems(id));
    }

    /**
     * 新增或更新（头 insert/update，明细整体替换，diff_qty 后端计算）
     */
    @Transactional
    public StockCheckVO save(StockCheckSaveDTO dto) {
        Long tenantId = TenantContext.getTenantId();
        StockCheckDO entity = stockCheckAssembler.toDO(dto);
        List<StockCheckItemDO> items = stockCheckAssembler.toItemDOList(dto.getItems());
        if (items == null) {
            items = new ArrayList<>();
        }
        // 是否新增：id 为空视为新建，用于区分操作日志动作
        boolean isNew = entity.getId() == null;
        // 变更前状态：更新时取原单据状态，新增为 null
        Integer fromStatus = null;
        if (isNew) {
            Long exist = stockCheckMapper.selectCount(new QueryWrapper<StockCheckDO>()
                    .eq("tenant_id", tenantId)
                    .eq("check_no", entity.getCheckNo()));
            if (exist > 0) {
                throw new BizException(400, ErrorMsg.basicCodeExists(RESOURCE_NAME, entity.getCheckNo()));
            }
            if (entity.getCheckDate() == null) {
                entity.setCheckDate(LocalDate.now());
            }
            if (entity.getStatus() == null) {
                entity.setStatus(1);
            }
            entity.setTenantId(tenantId);
            stockCheckMapper.insert(entity);
        } else {
            StockCheckDO current = stockCheckMapper.selectById(entity.getId());
            if (current == null || !tenantId.equals(current.getTenantId())) {
                throw new NotFoundException(ErrorMsg.basicNotFound(RESOURCE_NAME));
            }
            fromStatus = current.getStatus();
            Long exist = stockCheckMapper.selectCount(new QueryWrapper<StockCheckDO>()
                    .eq("tenant_id", tenantId)
                    .eq("check_no", entity.getCheckNo())
                    .ne("id", entity.getId()));
            if (exist > 0) {
                throw new BizException(400, ErrorMsg.basicCodeExists(RESOURCE_NAME, entity.getCheckNo()));
            }
            stockCheckMapper.updateById(entity);
            // 明细整体替换：先物理删除旧明细
            stockCheckItemMapper.delete(new QueryWrapper<StockCheckItemDO>().eq("check_id", entity.getId()));
        }
        for (StockCheckItemDO it : items) {
            it.setCheckId(entity.getId());
            it.setDiffQty(diff(it.getActualQty(), it.getSystemQty()));
            stockCheckItemMapper.insert(it);
        }
        StockCheckDO saved = stockCheckMapper.selectById(entity.getId());
        // 单据操作日志：落库成功后记录，与业务同事务
        flowLogService.recordStatus(FlowBizTypeEnum.STOCK_CHECK, saved.getId(), saved.getCheckNo(),
                isNew ? FlowActionEnum.CREATE : FlowActionEnum.UPDATE,
                fromStatus, saved.getStatus());
        // 复核待办闭环：存在差异项且未复核完成 → 投递；复核完成(已盘)或无差异 → 撤销
        syncReviewTodo(saved, items);
        return stockCheckAssembler.toVO(saved, items);
    }

    /**
     * 删除（物理删除头 + 明细）
     */
    @Transactional
    public void delete(Long id) {
        StockCheckDO current = stockCheckMapper.selectById(id);
        if (current == null || !TenantContext.getTenantId().equals(current.getTenantId())) {
            throw new NotFoundException(ErrorMsg.basicNotFound(RESOURCE_NAME));
        }
        stockCheckItemMapper.delete(new QueryWrapper<StockCheckItemDO>().eq("check_id", id));
        stockCheckMapper.deleteById(id);
        // 单据操作日志：删除落库成功后记录，与业务同事务
        flowLogService.recordStatus(FlowBizTypeEnum.STOCK_CHECK, id, current.getCheckNo(),
                FlowActionEnum.DELETE, current.getStatus(), null);
    }

    /** 查询盘点明细 */
    private List<StockCheckItemDO> listItems(Long checkId) {
        return stockCheckItemMapper.selectList(new QueryWrapper<StockCheckItemDO>()
                .eq("check_id", checkId)
                .orderByAsc("id"));
    }

    /** 差异 = 实盘 - 系统（实盘为空则差异为空，系统为空按 0 计） */
    private static BigDecimal diff(BigDecimal actualQty, BigDecimal systemQty) {
        if (actualQty == null) {
            return null;
        }
        BigDecimal sys = systemQty == null ? BigDecimal.ZERO : systemQty;
        return actualQty.subtract(sys);
    }

    /**
     * 同步「库存盘点待复核」待办：生成差异项后投递给角色 WAREHOUSE + ADMIN，复核完成(已盘)时撤销。
     *
     * @param check 已落库的盘点单
     * @param items 盘点明细（diffQty 已回填）
     */
    private void syncReviewTodo(StockCheckDO check, List<StockCheckItemDO> items) {
        // 是否存在差异项
        boolean hasDiff = false;
        for (StockCheckItemDO item : items) {
            if (item.getDiffQty() != null && item.getDiffQty().compareTo(BigDecimal.ZERO) != 0) {
                hasDiff = true;
                break;
            }
        }
        if (Integer.valueOf(STATUS_CHECKED).equals(check.getStatus()) || !hasDiff) {
            // 复核完成或无差异 → 办结，关闭待办
            notifyService.revoke(DEDUP_STOCK_CHECK_REVIEW + check.getId());
            return;
        }
        // 待复核：投递待办
        String title = "库存盘点待复核";
        String content = "盘点单 " + check.getCheckNo() + " 存在差异项，请及时复核";
        NotifySendCmd cmd = buildTodo(NotifyLevelEnum.P2, title, content,
                NotifyBizTypeEnum.STOCK_CHECK.getCode(), check.getId(), check.getCheckNo(),
                ROUTE_STOCK_CHECK, DEDUP_STOCK_CHECK_REVIEW + check.getId());
        notifyService.sendToRole(ROLE_WAREHOUSE, cmd);
        notifyService.sendToRole(ROLE_ADMIN, cmd);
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
