package com.ledge.inventory.repository;

import com.ledge.inventory.domain.Product;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {
    List<Product> findByCompanyIdAndActiveTrueOrderByNameAsc(Long companyId);
    Optional<Product> findByIdAndCompanyId(Long id, Long companyId);
    boolean existsByCompanyIdAndSku(Long companyId, String sku);
}
