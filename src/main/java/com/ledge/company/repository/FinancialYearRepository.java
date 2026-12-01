package com.ledge.company.repository;

import com.ledge.company.domain.FinancialYear;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface FinancialYearRepository extends JpaRepository<FinancialYear, Long> {
    List<FinancialYear> findByCompanyIdOrderByStartDateDesc(Long companyId);
    Optional<FinancialYear> findByIdAndCompanyId(Long id, Long companyId);
    Optional<FinancialYear> findFirstByCompanyIdAndActiveTrueOrderByStartDateDesc(Long companyId);
    Optional<FinancialYear> findFirstByCompanyIdAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
            Long companyId, LocalDate date1, LocalDate date2
    );
}
