package com.jinxu.mes.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jinxu.mes.assembler.BasicAssembler;
import com.jinxu.mes.common.exception.BizException;
import com.jinxu.mes.common.exception.NotFoundException;
import com.jinxu.mes.common.exception.ErrorMsg;
import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.dto.ProcessSaveDTO;
import com.jinxu.mes.entity.OrderTaskDO;
import com.jinxu.mes.entity.ProcessDO;
import com.jinxu.mes.mapper.OrderTaskMapper;
import com.jinxu.mes.mapper.ProcessMapper;
import com.jinxu.mes.tenant.TenantContext;
import com.jinxu.mes.vo.ProcessVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 工序档案服务
 */
@Service
@RequiredArgsConstructor
public class ProcessService {

    /** 资源名称（错误文案用） */
    private static final String RESOURCE_NAME = "工序";

    private final ProcessMapper processMapper;
    private final OrderTaskMapper orderTaskMapper;
    private final BasicAssembler basicAssembler;

    /**
     * 分页查询（按编码/名称模糊匹配，租户隔离，id 倒序）
     */
    public PageResult<ProcessVO> page(long page, long pageSize, String keyword) {
        QueryWrapper<ProcessDO> qw = new QueryWrapper<>();
        qw.eq("tenant_id", TenantContext.getTenantId());
        if (keyword != null && !keyword.isBlank()) {
            qw.and(w -> w.like("process_code", keyword).or().like("process_name", keyword));
        }
        qw.orderByDesc("id");
        Page<ProcessDO> p = processMapper.selectPage(Page.of(page, pageSize), qw);
        return PageResult.of(basicAssembler.toProcessVOList(p.getRecords()), p.getTotal(), page, pageSize);
    }

    /**
     * 详情（跨租户不可见）
     */
    public ProcessVO getById(Long id) {
        ProcessDO d = processMapper.selectById(id);
        if (d == null || !TenantContext.getTenantId().equals(d.getTenantId())) {
            throw new NotFoundException(ErrorMsg.basicNotFound(RESOURCE_NAME));
        }
        return basicAssembler.toProcessVO(d);
    }

    /**
     * 新增或更新（编码同租户内唯一）
     */
    @Transactional
    public ProcessVO save(ProcessSaveDTO dto) {
        ProcessDO entity = basicAssembler.toProcessDO(dto);
        Long tenantId = TenantContext.getTenantId();
        if (entity.getId() == null) {
            Long exist = processMapper.selectCount(new QueryWrapper<ProcessDO>()
                    .eq("tenant_id", tenantId)
                    .eq("process_code", entity.getProcessCode()));
            if (exist > 0) {
                throw new BizException(400, ErrorMsg.basicCodeExists(RESOURCE_NAME, entity.getProcessCode()));
            }
            entity.setTenantId(tenantId);
            processMapper.insert(entity);
        } else {
            ProcessDO current = processMapper.selectById(entity.getId());
            if (current == null || !tenantId.equals(current.getTenantId())) {
                throw new NotFoundException(ErrorMsg.basicNotFound(RESOURCE_NAME));
            }
            processMapper.updateById(entity);
        }
        return basicAssembler.toProcessVO(entity);
    }

    /**
     * 删除（逻辑删除，被派工任务引用的工序不可删除）
     */
    @Transactional
    public void delete(Long id) {
        ProcessDO current = processMapper.selectById(id);
        if (current == null || !TenantContext.getTenantId().equals(current.getTenantId())) {
            throw new NotFoundException(ErrorMsg.basicNotFound(RESOURCE_NAME));
        }
        Long refs = orderTaskMapper.selectCount(new QueryWrapper<OrderTaskDO>()
                .eq("process_id", id)
                .eq("tenant_id", TenantContext.getTenantId()));
        if (refs > 0) {
            throw new BizException(ErrorMsg.basicInUse(RESOURCE_NAME));
        }
        processMapper.deleteById(id);
    }
}
