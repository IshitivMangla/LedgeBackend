package com.ledge.transportation.repository;

import com.ledge.transportation.domain.ProofOfDelivery;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ProofOfDeliveryRepository extends JpaRepository<ProofOfDelivery, Long> {
    List<ProofOfDelivery> findByCompanyIdAndDeliveryConfirmationId(Long companyId, Long deliveryConfirmationId);
}
