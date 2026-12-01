package com.ledge.banking.repository;

import com.ledge.banking.domain.Payment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    List<Payment> findByCompanyIdAndFinancialYearIdOrderByPaymentDateDescIdDesc(Long companyId, Long financialYearId);
}
