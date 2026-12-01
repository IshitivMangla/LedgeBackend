package com.ledge.accounting.repository;

import com.ledge.accounting.domain.Ledger;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface LedgerRepository extends JpaRepository<Ledger, Long> {
    List<Ledger> findByCompanyIdAndActiveTrueOrderByNameAsc(Long companyId);
    Optional<Ledger> findByIdAndCompanyId(Long id, Long companyId);
    Optional<Ledger> findByCompanyIdAndCode(Long companyId, String code);
    boolean existsByCompanyIdAndCode(Long companyId, String code);
}
