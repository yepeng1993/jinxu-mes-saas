package com.jinxu.mes.tenant;

import com.baomidou.mybatisplus.extension.plugins.handler.TenantLineHandler;
import lombok.RequiredArgsConstructor;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.LongValue;

/**
 * 多租户行级隔离处理器（MyBatis-Plus 插件级兜底）。
 *
 * <p>本类是租户隔离的<b>最后一道防线</b>：无论业务代码是否手写了 {@code tenant_id} 条件，
 * 只要目标表含 {@code tenant_id} 列，其 SQL 都会被强制拼接 {@code tenant_id = 当前租户}，
 * 从而杜绝「漏写租户条件 → 跨租户数据泄露」。手写条件与插件条件重复时 PostgreSQL 允许
 * 重复谓词，不影响语义。</p>
 *
 * <p><b>无租户上下文时 fail-fast</b>：{@link #getTenantId()} 取不到 tenantId 会直接抛异常
 * 中断 SQL 构建。这是刻意选择——宁可请求报错，也绝不退化成「不加任何条件」的全表查询。
 * 因此凡是不经过鉴权拦截器、也不主动设置租户上下文的 DB 访问（登录、跨租户归档任务等），
 * 必须显式使用 {@code @InterceptorIgnore(tenantLine = "true")} 豁免。</p>
 *
 * <p><b>豁免规则</b>：不含 {@code tenant_id} 列的表（平台级 RBAC、单据明细子表等）
 * 由 {@link TenantTableRegistry} 识别后跳过，避免拼出非法列名。</p>
 *
 * @author jinxu
 */
@RequiredArgsConstructor
public class MesTenantLineHandler implements TenantLineHandler {

    /** 租户隔离表登记表 */
    private final TenantTableRegistry tenantTableRegistry;

    @Override
    public Expression getTenantId() {
        // 取不到租户上下文即抛异常，绝不退化为无条件查询
        return new LongValue(TenantContext.getTenantId());
    }

    @Override
    public String getTenantIdColumn() {
        return "tenant_id";
    }

    @Override
    public boolean ignoreTable(String tableName) {
        // 仅对确实含 tenant_id 列的表拼接租户条件
        return !tenantTableRegistry.isTenantTable(tableName);
    }
}
