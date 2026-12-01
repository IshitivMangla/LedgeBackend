package com.ledge.operations.repository;

import com.ledge.operations.domain.BillOfMaterial;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BillOfMaterialRepository extends JpaRepository<BillOfMaterial, Long> {
    List<BillOfMaterial> findByCompanyIdAndActiveTrueOrderByNameAsc(Long companyId);
    Optional<BillOfMaterial> findByIdAndCompanyId(Long id, Long companyId);
}
