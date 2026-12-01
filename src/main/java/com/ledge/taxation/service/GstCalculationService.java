package com.ledge.taxation.service;

import com.ledge.common.util.MoneyUtils;
import com.ledge.taxation.domain.TaxRuleConfig;
import com.ledge.taxation.repository.TaxRuleConfigRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

@Service
public class GstCalculationService {
    private final TaxRuleConfigRepository ruleConfigRepository;

    public GstCalculationService(TaxRuleConfigRepository ruleConfigRepository) {
        this.ruleConfigRepository = ruleConfigRepository;
    }

    public record LineTaxBreakdown(
            BigDecimal taxableAmount,
            BigDecimal cgstAmount,
            BigDecimal sgstAmount,
            BigDecimal igstAmount,
            BigDecimal cessAmount,
            BigDecimal lineTotal
    ) {}

    public String determineSupplyType(
            String companyStateCode,
            String placeOfSupplyStateCode,
            boolean exemptOrNil
    ) {
        if (exemptOrNil) {
            return "EXEMPT";
        }
        return companyStateCode.trim().equalsIgnoreCase(placeOfSupplyStateCode.trim())
                ? "INTRA_STATE"
                : "INTER_STATE";
    }

    public LineTaxBreakdown computeLineTax(
            BigDecimal quantity,
            BigDecimal unitPrice,
            BigDecimal discountAmount,
            BigDecimal gstRatePercent,
            BigDecimal cessRatePercent,
            String supplyType
    ) {
        BigDecimal gross = MoneyUtils.scale(quantity.multiply(unitPrice));
        BigDecimal discount = MoneyUtils.scale(discountAmount);
        BigDecimal taxable = MoneyUtils.scale(gross.subtract(discount).max(BigDecimal.ZERO));

        if ("EXEMPT".equals(supplyType) || "ZERO_RATED".equals(supplyType) || MoneyUtils.isZero(gstRatePercent)) {
            return new LineTaxBreakdown(taxable, MoneyUtils.ZERO, MoneyUtils.ZERO, MoneyUtils.ZERO, MoneyUtils.ZERO, taxable);
        }

        BigDecimal cgst = MoneyUtils.ZERO;
        BigDecimal sgst = MoneyUtils.ZERO;
        BigDecimal igst = MoneyUtils.ZERO;

        if ("INTRA_STATE".equals(supplyType)) {
            BigDecimal halfRate = gstRatePercent.divide(new BigDecimal("2"), 4, RoundingMode.HALF_UP);
            cgst = MoneyUtils.percentage(taxable, halfRate);
            sgst = MoneyUtils.percentage(taxable, halfRate);
        } else {
            igst = MoneyUtils.percentage(taxable, gstRatePercent);
        }

        BigDecimal cess = MoneyUtils.percentage(taxable, cessRatePercent);
        BigDecimal total = MoneyUtils.scale(taxable.add(cgst).add(sgst).add(igst).add(cess));
        return new LineTaxBreakdown(taxable, cgst, sgst, igst, cess, total);
    }

    public BigDecimal getNumericRule(Long companyId, String ruleCode, LocalDate date, BigDecimal fallback) {
        return ruleConfigRepository.findActiveRuleForDate(companyId, ruleCode, date).stream()
                .findFirst()
                .map(TaxRuleConfig::getNumericValue)
                .orElse(fallback);
    }
}
