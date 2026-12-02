package com.ledge.transportation.repository;

import com.ledge.transportation.domain.FreightCharge;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.util.List;

public interface FreightChargeRepository extends JpaRepository<FreightCharge, Long> {
    List<FreightCharge> findByCompanyIdAndShipmentId(Long companyId, Long shipmentId);
    List<FreightCharge> findByCompanyIdOrderByCreatedAtDesc(Long companyId);

    @Query("SELECT COALESCE(SUM(f.totalFreight), 0) FROM FreightCharge f WHERE f.companyId = :companyId")
    BigDecimal sumTotalFreightByCompany(Long companyId);
}
