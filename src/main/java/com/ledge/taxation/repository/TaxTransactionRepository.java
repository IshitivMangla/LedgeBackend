package com.ledge.taxation.repository;

import com.ledge.taxation.domain.TaxTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface TaxTransactionRepository extends JpaRepository<TaxTransaction, Long> {
    interface GstPayableTotals {
        BigDecimal getCgstPayable();
        BigDecimal getSgstPayable();
        BigDecimal getIgstPayable();
    }

    @Query("""
            SELECT COALESCE(SUM(CASE
                       WHEN tx.direction = 'OUTPUT' THEN tx.cgstAmount
                       WHEN tx.direction = 'INPUT' AND tx.itcEligible = true THEN -tx.cgstAmount
                       ELSE 0 END), 0) AS cgstPayable,
                   COALESCE(SUM(CASE
                       WHEN tx.direction = 'OUTPUT' THEN tx.sgstAmount
                       WHEN tx.direction = 'INPUT' AND tx.itcEligible = true THEN -tx.sgstAmount
                       ELSE 0 END), 0) AS sgstPayable,
                   COALESCE(SUM(CASE
                       WHEN tx.direction = 'OUTPUT' THEN tx.igstAmount
                       WHEN tx.direction = 'INPUT' AND tx.itcEligible = true THEN -tx.igstAmount
                       ELSE 0 END), 0) AS igstPayable
            FROM TaxTransaction tx
            WHERE tx.companyId = :companyId AND tx.financialYearId = :financialYearId
            """)
    GstPayableTotals summarizePayables(Long companyId, Long financialYearId);

    List<TaxTransaction> findByCompanyIdAndFinancialYearIdAndTransactionDateBetweenOrderByTransactionDateAsc(
            Long companyId, Long financialYearId, LocalDate fromDate, LocalDate toDate
    );
    List<TaxTransaction> findByCompanyIdAndFinancialYearIdOrderByTransactionDateDescIdDesc(
            Long companyId, Long financialYearId
    );
    List<TaxTransaction> findByCompanyIdAndVoucherId(Long companyId, Long voucherId);
}
