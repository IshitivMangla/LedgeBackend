package com.ledge.transportation.repository;

import com.ledge.transportation.domain.Shipment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.Collection;

public interface ShipmentRepository extends JpaRepository<Shipment, Long> {
    List<Shipment> findByCompanyIdOrderByShipmentDateDescIdDesc(Long companyId);
    long countByCompanyId(Long companyId);
    long countByCompanyIdAndStatusIn(Long companyId, Collection<Shipment.Status> statuses);
    Optional<Shipment> findByIdAndCompanyId(Long id, Long companyId);
}
