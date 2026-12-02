package com.ledge.transportation.repository;

import com.ledge.transportation.domain.EWayBill;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface EWayBillRepository extends JpaRepository<EWayBill, Long> {
    List<EWayBill> findByCompanyIdOrderByUpdatedAtDesc(Long companyId);
    Optional<EWayBill> findByCompanyIdAndShipmentId(Long companyId, Long shipmentId);
    Optional<EWayBill> findByIdAndCompanyId(Long id, Long companyId);
    long countByCompanyIdAndEwayBillRequiredTrueAndStatus(Long companyId, EWayBill.Status status);
}
