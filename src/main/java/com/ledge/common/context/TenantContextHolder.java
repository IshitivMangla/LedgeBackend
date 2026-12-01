package com.ledge.common.context;

import com.ledge.common.error.BusinessException;
import org.springframework.http.HttpStatus;

public final class TenantContextHolder {
    private static final ThreadLocal<TenantContext> HOLDER = new ThreadLocal<>();

    private TenantContextHolder() {}

    public static void set(TenantContext context) {
        HOLDER.set(context);
    }

    public static TenantContext get() {
        return HOLDER.get();
    }

    public static TenantContext requireCompanyContext() {
        TenantContext ctx = HOLDER.get();
        if (ctx == null || ctx.companyId() == null) {
            throw new BusinessException(
                    HttpStatus.BAD_REQUEST,
                    "COMPANY_CONTEXT_REQUIRED",
                    "X-Company-Id header is required for this operation"
            );
        }
        return ctx;
    }

    public static void clear() {
        HOLDER.remove();
    }
}
