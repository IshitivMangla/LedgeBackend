package com.ledge.transportation.repository;

import com.ledge.transportation.domain.Transporter;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TransporterRepository extends JpaRepository<Transporter, Long> {
    List<Transporter> findByCompanyIdAndActiveTrueOrderByNameAsc(Long companyId);
    Optional<Transporter> findByIdAndCompanyId(Long id, Long companyId);
}
