package com.ledge.inventory.repository;

import com.ledge.inventory.domain.Warehouse;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface WarehouseRepository extends JpaRepository<Warehouse, Long> {
    List<Warehouse> findByCompanyIdAndActiveTrueOrderByIsDefaultDescNameAsc(Long companyId);
    Optional<Warehouse> findByIdAndCompanyId(Long id, Long companyId);
    Optional<Warehouse> findFirstByCompanyIdAndIsDefaultTrue(Long companyId);
}
