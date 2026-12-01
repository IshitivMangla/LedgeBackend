package com.ledge.taxation.repository;

import com.ledge.taxation.domain.TaxRate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TaxRateRepository extends JpaRepository<TaxRate, Long> {
    List<TaxRate> findByCompanyIdAndActiveTrueOrderByGstRateAsc(Long companyId);
}
