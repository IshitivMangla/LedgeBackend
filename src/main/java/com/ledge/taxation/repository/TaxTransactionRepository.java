package com.ledge.taxation.repository;

import com.ledge.taxation.domain.TaxTransaction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface TaxTransactionRepository extends JpaRepository<TaxTransaction, Long> {
    List<TaxTransaction> findByCompanyIdAndFinancialYearIdAndTransactionDateBetweenOrderByTransactionDateAsc(
            Long companyId, Long financialYearId, LocalDate fromDate, LocalDate toDate
    );
    List<TaxTransaction> findByCompanyIdAndFinancialYearIdOrderByTransactionDateDescIdDesc(
            Long companyId, Long financialYearId
    );
    List<TaxTransaction> findByCompanyIdAndVoucherId(Long companyId, Long voucherId);
}
