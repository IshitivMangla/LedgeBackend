package com.ledge.transportation.repository;

import com.ledge.transportation.domain.Shipment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ShipmentRepository extends JpaRepository<Shipment, Long> {
    List<Shipment> findByCompanyIdOrderByShipmentDateDescIdDesc(Long companyId);
    Optional<Shipment> findByIdAndCompanyId(Long id, Long companyId);
}
