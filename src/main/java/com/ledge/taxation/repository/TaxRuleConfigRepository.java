package com.ledge.taxation.repository;

import com.ledge.taxation.domain.TaxRuleConfig;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface TaxRuleConfigRepository extends JpaRepository<TaxRuleConfig, Long> {
    List<TaxRuleConfig> findByCompanyIdAndActiveTrueOrderByRuleCodeAscVersionNoDesc(Long companyId);

    @Query("""
            SELECT r FROM TaxRuleConfig r
            WHERE r.companyId = :companyId
              AND r.ruleCode = :ruleCode
              AND r.active = true
              AND r.effectiveFrom <= :asOfDate
              AND (r.effectiveTo IS NULL OR r.effectiveTo >= :asOfDate)
            ORDER BY r.versionNo DESC
            """)
    List<TaxRuleConfig> findActiveRuleForDate(Long companyId, String ruleCode, LocalDate asOfDate);
}
