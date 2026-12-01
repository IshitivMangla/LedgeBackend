package com.ledge.operations.repository;

import com.ledge.operations.domain.Salary;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SalaryRepository extends JpaRepository<Salary, Long> {
    List<Salary> findByCompanyIdAndFinancialYearIdOrderBySalaryMonthDescIdDesc(Long companyId, Long financialYearId);
}
