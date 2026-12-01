package com.ledge.audit.repository;

import com.ledge.audit.domain.AuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {
    Page<AuditLog> findByCompanyIdOrderByCreatedAtDesc(Long companyId, Pageable pageable);
    Page<AuditLog> findByCompanyIdAndModuleNameOrderByCreatedAtDesc(Long companyId, String moduleName, Pageable pageable);
}
