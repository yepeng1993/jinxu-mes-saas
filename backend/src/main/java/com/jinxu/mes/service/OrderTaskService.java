package com.jinxu.mes.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jinxu.mes.assembler.OrderTaskAssembler;
import com.jinxu.mes.common.exception.BizException;
import com.jinxu.mes.common.exception.NotFoundException;
import com.jinxu.mes.common.exception.ErrorMsg;
import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.dto.OrderTaskSaveDTO;
import com.jinxu.mes.entity.OrderTaskDO;
import com.jinxu.mes.enums.FlowActionEnum;
import com.jinxu.mes.enums.FlowBizTypeEnum;
import com.jinxu.mes.mapper.OrderTaskMapper;
import com.jinxu.mes.tenant.TenantContext;
import com.jinxu.mes.vo.OrderTaskVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

/**
 * 派工任务服务
 */
@Service
@RequiredArgsConstructor
public class OrderTaskService {

    /** 资源名称（错误文案用） */
    private static final String RESOURCE_NAME = "派工任务";

    private final OrderTaskMapper orderTaskMapper;
    private final OrderTaskAssembler orderTaskAssembler;
    private final FlowLogService flowLogService;

    /**
     * 分页查询（按工序名称快照模糊、状态精确，租户隔离，id 倒序）
     */
    public PageResult<OrderTaskVO> page(long page, long pageSize, String keyword, Integer status) {
        QueryWrapper<OrderTaskDO> qw = new QueryWrapper<>();
        qw.eq("tenant_id", TenantContext.getTenantId());
        if (keyword != null && !keyword.isBlank()) {
            qw.like("process_name_snapshot", keyword);
        }
        if (status != null) {
            qw.eq("status", status);
        }
        qw.orderByDesc("id");
        Page<OrderTaskDO> p = orderTaskMapper.selectPage(Page.of(page, pageSize), qw);
        return PageResult.of(orderTaskAssembler.toVOList(p.getRecords()), p.getTotal(), page, pageSize);
    }

    /**
     * 详情（跨租户不可见）
     */
    public OrderTaskVO getById(Long id) {
        OrderTaskDO d = orderTaskMapper.selectById(id);
        if (d == null || !TenantContext.getTenantId().equals(d.getTenantId())) {
            throw new NotFoundException(ErrorMsg.basicNotFound(RESOURCE_NAME));
        }
        return orderTaskAssembler.toVO(d);
    }

    /**
     * 新增或更新（计划数量必须大于 0）
     */
    @Transactional
    public OrderTaskVO save(OrderTaskSaveDTO dto) {
        BigDecimal planQty = dto.getPlanQuantity();
        if (planQty == null || planQty.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BizException(ErrorMsg.QTY_MUST_POSITIVE);
        }
        OrderTaskDO entity = orderTaskAssembler.toDO(dto);
        Long tenantId = TenantContext.getTenantId();
        if (entity.getId() == null) {
            entity.setTenantId(tenantId);
            if (entity.getFinishedQty() == null) {
                entity.setFinishedQty(BigDecimal.ZERO);
            }
            if (entity.getDefectQty() == null) {
                entity.setDefectQty(BigDecimal.ZERO);
            }
            if (entity.getStatus() == null) {
                entity.setStatus(1);
            }
            orderTaskMapper.insert(entity);
            // 记录手动派工日志（与业务同一事务）
            flowLogService.recordAction(FlowBizTypeEnum.ORDER_TASK, entity.getId(), null,
                    FlowActionEnum.DISPATCH, "手动派工：工序=" + entity.getProcessNameSnapshot());
        } else {
            OrderTaskDO current = orderTaskMapper.selectById(entity.getId());
            if (current == null || !tenantId.equals(current.getTenantId())) {
                throw new NotFoundException(ErrorMsg.basicNotFound(RESOURCE_NAME));
            }
            orderTaskMapper.updateById(entity);
        }
        return orderTaskAssembler.toVO(entity);
    }

    /**
     * 删除（逻辑删除）
     */
    @Transactional
    public void delete(Long id) {
        OrderTaskDO current = orderTaskMapper.selectById(id);
        if (current == null || !TenantContext.getTenantId().equals(current.getTenantId())) {
            throw new NotFoundException(ErrorMsg.basicNotFound(RESOURCE_NAME));
        }
        orderTaskMapper.deleteById(id);
        // 记录删除日志（与业务同一事务）
        flowLogService.recordAction(FlowBizTypeEnum.ORDER_TASK, id, null,
                FlowActionEnum.DELETE, "删除派工任务：工序=" + current.getProcessNameSnapshot());
    }
}
