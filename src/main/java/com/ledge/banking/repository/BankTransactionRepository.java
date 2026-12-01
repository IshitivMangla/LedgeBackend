package com.ledge.banking.repository;

import com.ledge.banking.domain.BankTransaction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BankTransactionRepository extends JpaRepository<BankTransaction, Long> {
    List<BankTransaction> findByCompanyIdAndBankAccountIdOrderByTransactionDateDescIdDesc(
            Long companyId, Long bankAccountId
    );
    boolean existsByCompanyIdAndBankAccountIdAndDedupHash(Long companyId, Long bankAccountId, String dedupHash);
    Optional<BankTransaction> findByIdAndCompanyId(Long id, Long companyId);
}
