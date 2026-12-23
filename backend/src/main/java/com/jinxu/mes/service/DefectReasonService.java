package com.jinxu.mes.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jinxu.mes.common.exception.BizException;
import com.jinxu.mes.common.exception.ErrorMsg;
import com.jinxu.mes.common.exception.NotFoundException;
import com.jinxu.mes.common.result.PageResult;
import com.jinxu.mes.dto.DefectReasonSaveDTO;
import com.jinxu.mes.entity.DefectReasonDO;
import com.jinxu.mes.mapper.DefectReasonMapper;
import com.jinxu.mes.tenant.TenantContext;
import com.jinxu.mes.vo.DefectReasonVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 不良原因字典服务
 * <p>供 H5 报工「不良原因」下拉与后台字典维护使用。表为纯字典表，同租户内 code 唯一。</p>
 */
@Service
@RequiredArgsConstructor
public class DefectReasonService {

    /** 资源名称（用于 NotFound 提示） */
    private static final String RESOURCE_NAME = "不良原因";

    private final DefectReasonMapper defectReasonMapper;

    /**
     * 分页查询不良原因
     *
     * @param page    页码
     * @param pageSize 每页条数
     * @param keyword 关键字（编码 / 名称 / 分类，模糊匹配）
     * @return 分页结果
     */
    public PageResult<DefectReasonVO> page(long page, long pageSize, String keyword) {
        QueryWrapper<DefectReasonDO> qw = new QueryWrapper<>();
        qw.eq("tenant_id", TenantContext.getTenantId());
        if (keyword != null && !keyword.isBlank()) {
            String kw = keyword.trim();
            qw.and(w -> w.like("code", kw).or().like("name", kw).or().like("category", kw));
        }
        qw.orderByAsc("code");
        Page<DefectReasonDO> p = defectReasonMapper.selectPage(Page.of(page, pageSize), qw);
        return PageResult.of(toVOList(p.getRecords()), p.getTotal(), page, pageSize);
    }

    /**
     * 不良原因下拉选项（报工「不良原因」选择用）
     *
     * @return 全部不良原因
     */
    public List<DefectReasonVO> options() {
        List<DefectReasonDO> list = defectReasonMapper.selectList(
                new QueryWrapper<DefectReasonDO>()
                        .eq("tenant_id", TenantContext.getTenantId())
                        .orderByAsc("code"));
        return toVOList(list);
    }

    /**
     * 新增或更新不良原因
     *
     * @param dto 请求参数
     * @return 保存后的字典项
     */
    @Transactional
    public DefectReasonVO save(DefectReasonSaveDTO dto) {
        Long tenantId = TenantContext.getTenantId();
        String code = dto.getCode().trim();
        // 同租户内编码唯一，防止重复字典项
        if (existsCode(tenantId, code, dto.getId())) {
            throw new BizException("不良原因编码已存在：" + code);
        }
        DefectReasonDO entity = new DefectReasonDO();
        entity.setId(dto.getId());
        entity.setTenantId(tenantId);
        entity.setCode(code);
        entity.setName(dto.getName().trim());
        entity.setCategory(dto.getCategory());
        if (dto.getId() == null) {
            defectReasonMapper.insert(entity);
        } else {
            // 更新前校验归属，避免越权改他租户数据
            loadById(dto.getId());
            defectReasonMapper.updateById(entity);
        }
        return toVO(defectReasonMapper.selectById(entity.getId()));
    }

    /**
     * 删除不良原因（物理删除，字典表无逻辑删除列）
     *
     * @param id 主键
     */
    @Transactional
    public void delete(Long id) {
        loadById(id);
        defectReasonMapper.deleteById(id);
    }

    /**
     * 编码是否已存在（同租户内）
     *
     * @param tenantId  租户ID
     * @param code      编码
     * @param excludeId 需排除的主键（更新时排除自身）
     * @return 是否存在
     */
    private boolean existsCode(Long tenantId, String code, Long excludeId) {
        QueryWrapper<DefectReasonDO> qw = new QueryWrapper<DefectReasonDO>()
                .eq("tenant_id", tenantId)
                .eq("code", code);
        if (excludeId != null) {
            qw.ne("id", excludeId);
        }
        return defectReasonMapper.selectCount(qw) > 0;
    }

    /**
     * 按主键加载并校验归属当前租户
     *
     * @param id 主键
     * @return 字典实体
     */
    private DefectReasonDO loadById(Long id) {
        DefectReasonDO d = defectReasonMapper.selectById(id);
        if (d == null || !TenantContext.getTenantId().equals(d.getTenantId())) {
            throw new NotFoundException(ErrorMsg.basicNotFound(RESOURCE_NAME));
        }
        return d;
    }

    private DefectReasonVO toVO(DefectReasonDO d) {
        if (d == null) {
            return null;
        }
        DefectReasonVO v = new DefectReasonVO();
        v.setId(d.getId());
        v.setCode(d.getCode());
        v.setName(d.getName());
        v.setCategory(d.getCategory());
        return v;
    }

    private List<DefectReasonVO> toVOList(List<DefectReasonDO> list) {
        if (list == null) {
            return List.of();
        }
        return list.stream().map(this::toVO).collect(Collectors.toList());
    }
}
