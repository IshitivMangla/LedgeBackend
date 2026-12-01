package com.ledge.transportation.repository;

import com.ledge.transportation.domain.DeliveryConfirmation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface DeliveryConfirmationRepository extends JpaRepository<DeliveryConfirmation, Long> {
    Optional<DeliveryConfirmation> findByCompanyIdAndShipmentId(Long companyId, Long shipmentId);
}
