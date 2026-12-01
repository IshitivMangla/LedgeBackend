package com.ledge.audit.service;

import com.ledge.audit.domain.AuditLog;
import com.ledge.audit.repository.AuditLogRepository;
import com.ledge.common.context.TenantContext;
import com.ledge.common.context.TenantContextHolder;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditService {
    private final AuditLogRepository auditLogRepository;
    private final ObjectMapper objectMapper;

    public AuditService(AuditLogRepository auditLogRepository, ObjectMapper objectMapper) {
        this.auditLogRepository = auditLogRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public void log(
            Long companyId,
            String moduleName,
            String entityType,
            Object entityId,
            String action,
            String summary,
            Object beforeState,
            Object afterState
    ) {
        TenantContext ctx = TenantContextHolder.get();
        AuditLog entry = new AuditLog();
        entry.setCompanyId(companyId != null ? companyId : (ctx != null ? ctx.companyId() : null));
        entry.setUserId(ctx != null ? ctx.userId() : null);
        entry.setActorEmail(ctx != null ? ctx.userEmail() : "SYSTEM");
        entry.setModuleName(moduleName);
        entry.setEntityType(entityType);
        entry.setEntityId(entityId != null ? String.valueOf(entityId) : null);
        entry.setAction(action);
        entry.setSummary(summary);
        entry.setBeforeState(toJson(beforeState));
        entry.setAfterState(toJson(afterState));
        auditLogRepository.save(entry);
    }

    @Transactional(readOnly = true)
    public Page<AuditLog> listForCompany(Long companyId, String moduleName, Pageable pageable) {
        if (moduleName != null && !moduleName.isBlank()) {
            return auditLogRepository.findByCompanyIdAndModuleNameOrderByCreatedAtDesc(companyId, moduleName, pageable);
        }
        return auditLogRepository.findByCompanyIdOrderByCreatedAtDesc(companyId, pageable);
    }

    private String toJson(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof String s) {
            return s;
        }
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            return String.valueOf(value);
        }
    }
}
