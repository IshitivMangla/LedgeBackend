package com.ledge.taxation.service;

import com.ledge.company.domain.Company;
import com.ledge.company.domain.FinancialYear;
import com.ledge.company.service.CompanyInitializer;
import com.ledge.taxation.domain.TaxRate;
import com.ledge.taxation.domain.TaxRuleConfig;
import com.ledge.taxation.repository.TaxRateRepository;
import com.ledge.taxation.repository.TaxRuleConfigRepository;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Component
@Order(3)
public class GstCompanyInitializer implements CompanyInitializer {
    private final TaxRateRepository taxRateRepository;
    private final TaxRuleConfigRepository ruleConfigRepository;

    public GstCompanyInitializer(
            TaxRateRepository taxRateRepository,
            TaxRuleConfigRepository ruleConfigRepository
    ) {
        this.taxRateRepository = taxRateRepository;
        this.ruleConfigRepository = ruleConfigRepository;
    }

    @Override
    @Transactional
    public void initializeForNewCompany(Company company, FinancialYear initialYear) {
        Long cid = company.getId();
        LocalDate effective = LocalDate.of(2017, 7, 1);

        List<BigDecimal> slabs = List.of(
                new BigDecimal("0"),
                new BigDecimal("5"),
                new BigDecimal("12"),
                new BigDecimal("18"),
                new BigDecimal("28")
        );
        for (BigDecimal slab : slabs) {
            TaxRate rate = new TaxRate();
            rate.setCompanyId(cid);
            rate.setCode("GST_" + slab.toPlainString());
            rate.setName("GST " + slab.toPlainString() + "%");
            rate.setGstRate(slab);
            BigDecimal half = slab.divide(new BigDecimal("2"));
            rate.setCgstRate(half);
            rate.setSgstRate(half);
            rate.setIgstRate(slab);
            rate.setEffectiveFrom(effective);
            taxRateRepository.save(rate);
        }

        saveRule(cid, "EWAYBILL_THRESHOLD", "E-Way Bill Consignment Value Threshold (INR)", new BigDecimal("50000.0000"), null, effective);
        saveRule(cid, "EINVOICE_TURNOVER_THRESHOLD", "E-Invoice Aggregate Turnover Threshold (INR)", new BigDecimal("50000000.0000"), null, effective);
        saveRule(cid, "ROUND_OFF_LIMIT", "Invoice Auto Round-Off Tolerance (INR)", new BigDecimal("1.0000"), null, effective);
    }

    private void saveRule(
            Long companyId, String code, String name, BigDecimal numVal, String textVal, LocalDate effectiveFrom
    ) {
        TaxRuleConfig cfg = new TaxRuleConfig();
        cfg.setCompanyId(companyId);
        cfg.setRuleCode(code);
        cfg.setRuleName(name);
        cfg.setNumericValue(numVal);
        cfg.setTextValue(textVal);
        cfg.setEffectiveFrom(effectiveFrom);
        cfg.setVersionNo(1);
        ruleConfigRepository.save(cfg);
    }
}
