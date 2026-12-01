package com.ledge.sales.repository;

import com.ledge.sales.domain.SalesInvoice;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SalesInvoiceRepository extends JpaRepository<SalesInvoice, Long> {
    List<SalesInvoice> findByCompanyIdAndFinancialYearIdOrderByInvoiceDateDescIdDesc(Long companyId, Long financialYearId);
    Optional<SalesInvoice> findByIdAndCompanyId(Long id, Long companyId);
}
