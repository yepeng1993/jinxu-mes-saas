package com.jinxu.mes.tenant;

import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 租户隔离表登记表。
 *
 * <p>启动时从数据库元数据一次性加载「含 {@code tenant_id} 列」的表名集合，供
 * {@link MesTenantLineHandler} 判定某张表是否需要强制拼接租户条件。</p>
 *
 * <p><b>为何动态加载而非硬编码清单</b>：硬编码清单会随建表脚本演进而失效——新增的
 * 无 {@code tenant_id} 表（如平台级 RBAC、单据明细子表）会被插件强行拼出非法列名而报错；
 * 反过来，若把带 {@code tenant_id} 的新表漏写进白名单，则直接造成跨租户数据泄露。
 * 动态加载让「是否隔离」与真实表结构始终一致，是多租户兜底长期不失效的关键。</p>
 *
 * <p><b>fail-fast</b>：元数据查询结果为空时直接抛异常终止启动，绝不允许出现
 * 「登记表为空 → 所有表都被忽略 → 租户隔离静默失效」这一最坏情况。</p>
 *
 * @author jinxu
 */
@Slf4j
@Component
public class TenantTableRegistry {

    /** 租户列名 */
    private static final String TENANT_COLUMN = "tenant_id";

    /** 元数据查询：当前模式下所有含 tenant_id 列的表 */
    private static final String SQL_TENANT_TABLES =
            "SELECT table_name FROM information_schema.columns "
                    + "WHERE table_schema = current_schema() AND column_name = ?";

    /** 含 tenant_id 的表名集合（统一小写、已去引号与模式名前缀） */
    private final Set<String> tenantTables;

    /**
     * 加载租户隔离表集合。
     *
     * @param jdbcTemplate JDBC 模板（启动期直接查元数据，不依赖 MyBatis）
     */
    public TenantTableRegistry(JdbcTemplate jdbcTemplate) {
        List<String> tableNames = jdbcTemplate.queryForList(SQL_TENANT_TABLES, String.class, TENANT_COLUMN);
        Set<String> tables = new HashSet<>(tableNames.size() * 2);
        for (String tableName : tableNames) {
            tables.add(normalize(tableName));
        }
        if (tables.isEmpty()) {
            throw new IllegalStateException("租户隔离表登记失败：information_schema 中未找到任何含 "
                    + TENANT_COLUMN + " 的表，为避免租户隔离静默失效，拒绝启动");
        }
        this.tenantTables = Set.copyOf(tables);
        log.info("[Tenant] 租户隔离表加载完成，共 {} 张", this.tenantTables.size());
        log.debug("[Tenant] 租户隔离表清单: {}", this.tenantTables);
    }

    /**
     * 判断表是否受租户隔离约束。
     *
     * @param tableName SQL 中出现的表名（可能带模式名前缀或引号）
     * @return true=该表含 tenant_id 列，必须拼接租户条件
     */
    public boolean isTenantTable(String tableName) {
        return tableName != null && tenantTables.contains(normalize(tableName));
    }

    /**
     * 表名归一化：去掉模式名前缀与引号并转小写，保证与元数据中的表名可比。
     *
     * @param tableName 原始表名
     * @return 归一化表名
     */
    private static String normalize(String tableName) {
        String name = tableName.trim();
        int dotIndex = name.lastIndexOf('.');
        if (dotIndex >= 0) {
            name = name.substring(dotIndex + 1);
        }
        return name.replace("\"", "").replace("`", "").toLowerCase(Locale.ROOT);
    }
}
