package com.ledge.banking.repository;

import com.ledge.banking.domain.BankAccount;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BankAccountRepository extends JpaRepository<BankAccount, Long> {
    List<BankAccount> findByCompanyIdAndActiveTrueOrderByAccountNameAsc(Long companyId);
    Optional<BankAccount> findByIdAndCompanyId(Long id, Long companyId);
}
