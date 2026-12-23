package com.jinxu.mes.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.TenantLineInnerInterceptor;
import com.jinxu.mes.tenant.MesTenantLineHandler;
import com.jinxu.mes.tenant.TenantContext;
import com.jinxu.mes.tenant.TenantTableRegistry;
import org.apache.ibatis.reflection.MetaObject;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.LocalDateTime;

/**
 * MyBatis Plus 配置
 * 1. 多租户行级隔离插件（兜底，防止跨租户数据泄露）
 * 2. 分页插件
 * 3. 自动填充：tenant_id / created_at / updated_at
 *
 * <p>租户隔离以插件为兜底：仅「含 tenant_id 列」的表参与条件拼接，判定依据来自启动期
 * 动态加载的 {@link TenantTableRegistry}，而非人工维护清单。</p>
 */
@Configuration
@MapperScan({"com.jinxu.mes.mapper", "com.jinxu.mes.agent.mapper"})
public class MybatisPlusConfig {

    /** 单页最大条数上限，防止大分页拖垮数据库 */
    private static final long MAX_PAGE_LIMIT = 200L;

    /**
     * MyBatis-Plus 插件链。
     *
     * <p>顺序遵循官方建议：多租户（改写 WHERE / JOIN ON）必须排在分页之前，
     * 否则分页的 count 语句会绕过租户条件。</p>
     *
     * @param tenantTableRegistry 租户隔离表登记表（启动期已加载）
     * @return 插件链
     */
    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor(TenantTableRegistry tenantTableRegistry) {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        // 多租户行级隔离兜底：含 tenant_id 的表强制拼接租户条件
        interceptor.addInnerInterceptor(new TenantLineInnerInterceptor(new MesTenantLineHandler(tenantTableRegistry)));
        PaginationInnerInterceptor pagination = new PaginationInnerInterceptor(DbType.POSTGRE_SQL);
        pagination.setMaxLimit(MAX_PAGE_LIMIT);
        interceptor.addInnerInterceptor(pagination);
        return interceptor;
    }

    /**
     * 自动填充：created_at / updated_at / is_deleted
     * 所有继承 BaseDO 的实体，insert 时自动填充
     *
     * <p>租户字段 tenantId 由实体显式赋值或由多租户插件补齐，此处仅在上下文存在时兜底填充。</p>
     */
    @Bean
    public MetaObjectHandler metaObjectHandler() {
        return new MetaObjectHandler() {
            @Override
            public void insertFill(MetaObject metaObject) {
                // tenant_id：上下文存在时填充；缺失时由多租户插件 fail-fast 拦截
                Long tenantId = TenantContext.getTenantIdOrNull();
                if (tenantId != null) {
                    this.strictInsertFill(metaObject, "tenantId", Long.class, tenantId);
                }
                this.strictInsertFill(metaObject, "createdAt", LocalDateTime.class, LocalDateTime.now());
                this.strictInsertFill(metaObject, "updatedAt", LocalDateTime.class, LocalDateTime.now());
                // isDeleted 默认 false
                this.strictInsertFill(metaObject, "isDeleted", Boolean.class, false);
            }

            @Override
            public void updateFill(MetaObject metaObject) {
                this.strictUpdateFill(metaObject, "updatedAt", LocalDateTime.class, LocalDateTime.now());
            }
        };
    }
}
