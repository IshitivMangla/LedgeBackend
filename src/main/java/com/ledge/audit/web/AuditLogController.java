package com.ledge.audit.web;

import com.ledge.audit.domain.AuditLog;
import com.ledge.audit.service.AuditService;
import com.ledge.common.context.TenantContextHolder;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin/audit-logs")
public class AuditLogController {
    private final AuditService auditService;

    public AuditLogController(AuditService auditService) {
        this.auditService = auditService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('AUDIT_VIEW')")
    public Page<AuditLog> list(
            @RequestParam(required = false) String module,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size
    ) {
        Long companyId = TenantContextHolder.requireCompanyContext().companyId();
        return auditService.listForCompany(companyId, module, PageRequest.of(page, Math.min(size, 200)));
    }
}
