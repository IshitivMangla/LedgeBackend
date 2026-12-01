package com.ledge.accounting.repository;

import com.ledge.accounting.domain.CostCentre;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CostCentreRepository extends JpaRepository<CostCentre, Long> {
    List<CostCentre> findByCompanyIdAndActiveTrueOrderByNameAsc(Long companyId);
    Optional<CostCentre> findByIdAndCompanyId(Long id, Long companyId);
}
