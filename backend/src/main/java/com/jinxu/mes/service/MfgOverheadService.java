package com.jinxu.mes.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jinxu.mes.assembler.MfgOverheadAssembler;
import com.jinxu.mes.common.exception.BizException;
import com.jinxu.mes.common.exception.NotFoundException;
import com.jinxu.mes.common.exception.ErrorMsg;
import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.dto.MfgOverheadSaveDTO;
import com.jinxu.mes.entity.MfgOverheadDO;
import com.jinxu.mes.mapper.MfgOverheadMapper;
import com.jinxu.mes.tenant.TenantContext;
import com.jinxu.mes.vo.MfgOverheadVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 制造费用服务
 */
@Service
@RequiredArgsConstructor
public class MfgOverheadService {

    /** 资源名称（错误文案用） */
    private static final String RESOURCE_NAME = "制造费用";

    private final MfgOverheadMapper mfgOverheadMapper;
    private final MfgOverheadAssembler mfgOverheadAssembler;

    /**
     * 分页查询（按费用期间模糊匹配，租户隔离，id 倒序）
     */
    public PageResult<MfgOverheadVO> page(long page, long pageSize, String keyword) {
        QueryWrapper<MfgOverheadDO> qw = new QueryWrapper<>();
        qw.eq("tenant_id", TenantContext.getTenantId());
        if (keyword != null && !keyword.isBlank()) {
            qw.like("period", keyword);
        }
        qw.orderByDesc("id");
        Page<MfgOverheadDO> p = mfgOverheadMapper.selectPage(Page.of(page, pageSize), qw);
        List<MfgOverheadVO> list = mfgOverheadAssembler.toVOList(p.getRecords());
        return PageResult.of(list, p.getTotal(), page, pageSize);
    }

    /**
     * 详情（跨租户不可见）
     */
    public MfgOverheadVO getById(Long id) {
        return mfgOverheadAssembler.toVO(loadById(id));
    }

    /**
     * 新增或更新
     */
    @Transactional
    public MfgOverheadVO save(MfgOverheadSaveDTO dto) {
        MfgOverheadDO entity = mfgOverheadAssembler.toDO(dto);
        if (entity.getId() == null) {
            entity.setTenantId(TenantContext.getTenantId());
            mfgOverheadMapper.insert(entity);
        } else {
            loadById(entity.getId());
            mfgOverheadMapper.updateById(entity);
        }
        return mfgOverheadAssembler.toVO(mfgOverheadMapper.selectById(entity.getId()));
    }

    /**
     * 删除（逻辑删除）
     */
    @Transactional
    public void delete(Long id) {
        loadById(id);
        mfgOverheadMapper.deleteById(id);
    }

    // ========= 私有 =========

    /** 加载并校验制造费用归属租户 */
    private MfgOverheadDO loadById(Long id) {
        MfgOverheadDO d = mfgOverheadMapper.selectById(id);
        if (d == null || !TenantContext.getTenantId().equals(d.getTenantId())) {
            throw new NotFoundException(ErrorMsg.basicNotFound(RESOURCE_NAME));
        }
        return d;
    }
}
