package com.ledge.operations.repository;

import com.ledge.operations.domain.Asset;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AssetRepository extends JpaRepository<Asset, Long> {
    List<Asset> findByCompanyIdOrderByNameAsc(Long companyId);
    Optional<Asset> findByIdAndCompanyId(Long id, Long companyId);
}
