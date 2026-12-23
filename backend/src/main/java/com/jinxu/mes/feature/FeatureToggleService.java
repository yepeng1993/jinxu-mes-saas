package com.jinxu.mes.feature;

import com.jinxu.mes.tenant.TenantContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * 租户功能开关查询服务。
 *
 * <p>统一封装「Redis 缓存 → t_tenant_feature 显式开关 → t_package_feature 行业包默认值」
 * 的读取逻辑，供 {@link FeatureAspect}（运行时鉴权）与
 * {@link com.jinxu.mes.agent.core.AgentRegistry}（能力可用性）共用，避免重复实现。</p>
 */
@Slf4j
@Service
public class FeatureToggleService {

    /** 缓存过期时间（小时） */
    private static final long CACHE_HOURS = 12L;

    private final StringRedisTemplate redis;
    private final JdbcTemplate jdbcTemplate;

    public FeatureToggleService(StringRedisTemplate redis, DataSource dataSource) {
        this.redis = redis;
        this.jdbcTemplate = new JdbcTemplate(dataSource);
    }

    /**
     * 判断某租户是否开启指定功能。
     *
     * @param tenantId   租户 ID
     * @param featureCode 功能编码
     * @return {@code true} 表示已开启
     */
    public boolean isEnabled(Long tenantId, String featureCode) {
        String key = cacheKey(tenantId, featureCode);
        String val = redis.opsForValue().get(key);
        if (val == null) {
            val = queryFromDb(tenantId, featureCode);
            redis.opsForValue().set(key, val, CACHE_HOURS, TimeUnit.HOURS);
        }
        return "true".equals(val);
    }

    /**
     * 加载某租户全部已开启的功能码集合。
     *
     * @param tenantId 租户 ID
     * @return 已开启的功能码集合
     */
    public Set<String> enabledFeatures(Long tenantId) {
        Set<String> enabled = new HashSet<>();
        try {
            List<String> codes = jdbcTemplate.queryForList(
                    "SELECT feature_code FROM t_package_feature WHERE package_code = ? AND default_on = true",
                    String.class, TenantContext.getIndustryPackage());
            enabled.addAll(codes);
            List<String> overrides = jdbcTemplate.queryForList(
                    "SELECT feature_code FROM t_tenant_feature WHERE tenant_id = ? AND enabled = true",
                    String.class, tenantId);
            enabled.addAll(overrides);
        } catch (Exception e) {
            log.error("加载租户功能开关失败, tenantId={}", tenantId, e);
        }
        return enabled;
    }

    private String cacheKey(Long tenantId, String featureCode) {
        return "tenant_features:" + tenantId + ":" + featureCode;
    }

    /**
     * 回源查询：优先租户显式开关，其次行业包默认值，查不到保守放行。
     *
     * @param tenantId   租户 ID
     * @param featureCode 功能编码
     * @return {@code "true"} / {@code "false"}
     */
    private String queryFromDb(Long tenantId, String featureCode) {
        try {
            List<String> explicit = jdbcTemplate.queryForList(
                    "SELECT enabled::text FROM t_tenant_feature WHERE tenant_id = ? AND feature_code = ?",
                    String.class, tenantId, featureCode);
            if (!explicit.isEmpty()) {
                return explicit.get(0);
            }
            List<String> def = jdbcTemplate.queryForList(
                    "SELECT default_on::text FROM t_package_feature WHERE package_code = ? AND feature_code = ?",
                    String.class, TenantContext.getIndustryPackage(), featureCode);
            return def.isEmpty() ? "false" : def.get(0);
        } catch (Exception e) {
            log.error("查询功能开关失败, tenantId={}, featureCode={}", tenantId, featureCode, e);
            return "true";
        }
    }
}
