package com.ledge.accounting.repository;

import com.ledge.accounting.domain.AccountGroup;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AccountGroupRepository extends JpaRepository<AccountGroup, Long> {
    List<AccountGroup> findByCompanyIdOrderByNatureAscNameAsc(Long companyId);
    Optional<AccountGroup> findByIdAndCompanyId(Long id, Long companyId);
    Optional<AccountGroup> findByCompanyIdAndCode(Long companyId, String code);
}
