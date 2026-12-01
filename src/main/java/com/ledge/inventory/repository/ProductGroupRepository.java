package com.ledge.inventory.repository;

import com.ledge.inventory.domain.ProductGroup;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ProductGroupRepository extends JpaRepository<ProductGroup, Long> {
    List<ProductGroup> findByCompanyIdOrderByNameAsc(Long companyId);
    Optional<ProductGroup> findByIdAndCompanyId(Long id, Long companyId);
}
