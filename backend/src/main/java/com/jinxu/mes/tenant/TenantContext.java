package com.jinxu.mes.tenant;

import com.jinxu.mes.common.exception.ErrorMsg;

/**
 * 租户上下文（线程变量）
 * 使用 ThreadLocal 存储当前请求的 tenantId
 */
public class TenantContext {

    private static final ThreadLocal<Long> TENANT_ID = new ThreadLocal<>();
    private static final ThreadLocal<String> TENANT_CODE = new ThreadLocal<>();
    private static final ThreadLocal<String> INDUSTRY_PACKAGE = new ThreadLocal<>();
    private static final ThreadLocal<Boolean> SAAS_MODE = new ThreadLocal<>();

    public static void setTenantId(Long tenantId) {
        TENANT_ID.set(tenantId);
    }

    public static Long getTenantId() {
        Long id = TENANT_ID.get();
        if (id == null) {
            throw new IllegalStateException(ErrorMsg.TENANT_CONTEXT_MISSING);
        }
        return id;
    }

    public static Long getTenantIdOrNull() {
        return TENANT_ID.get();
    }

    public static void setTenantCode(String code) {
        TENANT_CODE.set(code);
    }

    public static String getTenantCode() {
        return TENANT_CODE.get();
    }

    public static void setIndustryPackage(String pkg) {
        INDUSTRY_PACKAGE.set(pkg);
    }

    public static String getIndustryPackage() {
        return INDUSTRY_PACKAGE.get();
    }

    public static void setSaasMode(Boolean saas) {
        SAAS_MODE.set(saas);
    }

    public static Boolean isSaasMode() {
        Boolean s = SAAS_MODE.get();
        return s != null && s;
    }

    public static void clear() {
        TENANT_ID.remove();
        TENANT_CODE.remove();
        INDUSTRY_PACKAGE.remove();
        SAAS_MODE.remove();
    }
}
