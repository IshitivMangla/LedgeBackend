package com.ledge.transportation.repository;

import com.ledge.transportation.domain.DeliveryConfirmation;
import com.ledge.transportation.domain.ProofOfDelivery;
import com.ledge.transportation.domain.VehicleMovement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface VehicleMovementRepository extends JpaRepository<VehicleMovement, Long> {
    List<VehicleMovement> findByCompanyIdAndShipmentIdOrderByChangedAtAsc(Long companyId, Long shipmentId);
}
