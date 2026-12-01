package com.ledge.common.context;

import java.util.Set;

public record TenantContext(
        Long userId,
        String userEmail,
        Long companyId,
        Long branchId,
        Long financialYearId,
        Set<String> permissions
) {
    public boolean hasPermission(String permission) {
        return permissions != null && permissions.contains(permission);
    }
}
