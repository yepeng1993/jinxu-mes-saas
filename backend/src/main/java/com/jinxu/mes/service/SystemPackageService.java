package com.jinxu.mes.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.jinxu.mes.dto.FeatureToggleDTO;
import com.jinxu.mes.entity.IndustryPackageDO;
import com.jinxu.mes.entity.PackageFeatureDO;
import com.jinxu.mes.entity.TenantFeatureDO;
import com.jinxu.mes.mapper.IndustryPackageMapper;
import com.jinxu.mes.mapper.PackageFeatureMapper;
import com.jinxu.mes.mapper.TenantFeatureMapper;
import com.jinxu.mes.tenant.TenantContext;
import com.jinxu.mes.vo.IndustryPackageVO;
import com.jinxu.mes.vo.TenantFeatureVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 行业包配置服务
 * <p>t_industry_package / t_package_feature 为全局字典；t_tenant_feature 按租户存开关。</p>
 */
@Service
@RequiredArgsConstructor
public class SystemPackageService {

    private final IndustryPackageMapper industryPackageMapper;
    private final PackageFeatureMapper packageFeatureMapper;
    private final TenantFeatureMapper tenantFeatureMapper;

    /** 行业包列表（每个包附带其功能码列表） */
    public List<IndustryPackageVO> list() {
        List<IndustryPackageDO> packages = industryPackageMapper.selectList(
                new QueryWrapper<IndustryPackageDO>().orderByAsc("id"));
        Map<String, List<String>> codeMap = packageFeatureMapper.selectList(
                        new QueryWrapper<PackageFeatureDO>().orderByAsc("id"))
                .stream()
                .collect(Collectors.groupingBy(PackageFeatureDO::getPackageCode,
                        Collectors.mapping(PackageFeatureDO::getFeatureCode, Collectors.toList())));
        List<IndustryPackageVO> result = new ArrayList<>(packages.size());
        for (IndustryPackageDO p : packages) {
            IndustryPackageVO vo = new IndustryPackageVO();
            vo.setId(p.getId());
            vo.setPackageCode(p.getPackageCode());
            vo.setPackageName(p.getPackageName());
            vo.setDescription(p.getDescription());
            vo.setVersion(p.getVersion());
            vo.setEnabled(p.getEnabled());
            vo.setFeatureCodes(codeMap.getOrDefault(p.getPackageCode(), List.of()));
            result.add(vo);
        }
        return result;
    }

    /** 当前租户所属行业包的全部功能点及启用状态 */
    public List<TenantFeatureVO> features() {
        String packageCode = TenantContext.getIndustryPackage();
        if (packageCode == null) {
            return List.of();
        }
        List<PackageFeatureDO> features = packageFeatureMapper.selectList(
                new QueryWrapper<PackageFeatureDO>().eq("package_code", packageCode).orderByAsc("id"));
        Long tenantId = TenantContext.getTenantId();
        Map<String, Boolean> enabledMap = tenantFeatureMapper.selectList(
                        new QueryWrapper<TenantFeatureDO>().eq("tenant_id", tenantId))
                .stream()
                .collect(Collectors.toMap(TenantFeatureDO::getFeatureCode, TenantFeatureDO::getEnabled, (a, b) -> b));
        List<TenantFeatureVO> result = new ArrayList<>(features.size());
        for (PackageFeatureDO f : features) {
            TenantFeatureVO vo = new TenantFeatureVO();
            vo.setTenantId(tenantId);
            vo.setFeatureCode(f.getFeatureCode());
            vo.setFeatureName(f.getFeatureName());
            vo.setEnabled(enabledMap.getOrDefault(f.getFeatureCode(),
                    Boolean.TRUE.equals(f.getDefaultOn())));
            result.add(vo);
        }
        return result;
    }

    /** 启停当前租户的某个功能（存在则更新，不存在则新增） */
    @Transactional
    public void toggle(FeatureToggleDTO dto) {
        Long tenantId = TenantContext.getTenantId();
        TenantFeatureDO exist = tenantFeatureMapper.selectOne(new QueryWrapper<TenantFeatureDO>()
                .eq("tenant_id", tenantId)
                .eq("feature_code", dto.getFeatureCode())
                .last("limit 1"));
        if (exist == null) {
            TenantFeatureDO entity = new TenantFeatureDO();
            entity.setTenantId(tenantId);
            entity.setFeatureCode(dto.getFeatureCode());
            entity.setEnabled(dto.getEnabled());
            tenantFeatureMapper.insert(entity);
        } else {
            exist.setEnabled(dto.getEnabled());
            tenantFeatureMapper.updateById(exist);
        }
    }
}
