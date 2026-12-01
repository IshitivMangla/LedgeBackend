package com.ledge.transportation.repository;

import com.ledge.transportation.domain.FreightCharge;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface FreightChargeRepository extends JpaRepository<FreightCharge, Long> {
    List<FreightCharge> findByCompanyIdAndShipmentId(Long companyId, Long shipmentId);
    List<FreightCharge> findByCompanyIdOrderByCreatedAtDesc(Long companyId);
}
