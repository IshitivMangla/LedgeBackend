package com.ledge.company.repository;

import com.ledge.company.domain.Branch;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BranchRepository extends JpaRepository<Branch, Long> {
    List<Branch> findByCompanyIdOrderByHeadOfficeDescNameAsc(Long companyId);
    Optional<Branch> findByIdAndCompanyId(Long id, Long companyId);
    Optional<Branch> findFirstByCompanyIdAndHeadOfficeTrue(Long companyId);
}
