package com.ledge.transportation.repository;

import com.ledge.transportation.domain.Driver;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DriverRepository extends JpaRepository<Driver, Long> {
    List<Driver> findByCompanyIdOrderByNameAsc(Long companyId);
    Optional<Driver> findByIdAndCompanyId(Long id, Long companyId);
}
