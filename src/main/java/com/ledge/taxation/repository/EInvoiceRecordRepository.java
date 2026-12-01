package com.ledge.taxation.repository;

import com.ledge.taxation.domain.EInvoiceRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface EInvoiceRecordRepository extends JpaRepository<EInvoiceRecord, Long> {
    Optional<EInvoiceRecord> findByCompanyIdAndSalesInvoiceId(Long companyId, Long salesInvoiceId);
    List<EInvoiceRecord> findByCompanyIdOrderByUpdatedAtDesc(Long companyId);
}
