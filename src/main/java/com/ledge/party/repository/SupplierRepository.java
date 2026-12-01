package com.ledge.party.repository;

import com.ledge.party.domain.Supplier;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SupplierRepository extends JpaRepository<Supplier, Long> {
    List<Supplier> findByCompanyIdAndActiveTrueOrderByNameAsc(Long companyId);
    Optional<Supplier> findByIdAndCompanyId(Long id, Long companyId);
    boolean existsByCompanyIdAndCode(Long companyId, String code);
}
