package com.ledge.purchases.repository;

import com.ledge.purchases.domain.PurchaseInvoice;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PurchaseInvoiceRepository extends JpaRepository<PurchaseInvoice, Long> {
    List<PurchaseInvoice> findByCompanyIdAndFinancialYearIdOrderByInvoiceDateDescIdDesc(Long companyId, Long financialYearId);
    Optional<PurchaseInvoice> findByIdAndCompanyId(Long id, Long companyId);
    boolean existsByCompanyIdAndSupplierIdAndSupplierInvoiceNoIgnoreCase(
            Long companyId, Long supplierId, String supplierInvoiceNo
    );
    boolean existsByCompanyIdAndSupplierIdAndSupplierInvoiceNoIgnoreCaseAndIdNot(
            Long companyId, Long supplierId, String supplierInvoiceNo, Long id
    );
}
