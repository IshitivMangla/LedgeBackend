package com.ledge.inventory.repository;

import com.ledge.inventory.domain.Unit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UnitRepository extends JpaRepository<Unit, Long> {
    List<Unit> findByCompanyIdOrderByNameAsc(Long companyId);
    Optional<Unit> findByIdAndCompanyId(Long id, Long companyId);
    Optional<Unit> findByCompanyIdAndCode(Long companyId, String code);
}
